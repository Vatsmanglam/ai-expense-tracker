package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.ExpenseResponse;
import com.expenseai.tracker.dto.RecurringBillRequest;
import com.expenseai.tracker.dto.RecurringBillResponse;
import com.expenseai.tracker.entity.BillingFrequency;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.Expense;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.entity.PaymentMethod;
import com.expenseai.tracker.entity.RecurringBill;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.RecurringBillRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecurringBillService {

    private final RecurringBillRepository billRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;

    public RecurringBillService(
        RecurringBillRepository billRepository,
        CategoryRepository categoryRepository,
        UserRepository userRepository,
        ExpenseRepository expenseRepository
    ) {
        this.billRepository = billRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
    }

    public List<RecurringBillResponse> listForUser(Long userId) {
        return billRepository.findByUserIdOrderByNextDueDateAsc(userId)
            .stream()
            .map(RecurringBillResponse::from)
            .toList();
    }

    @Transactional
    public RecurringBillResponse create(Long userId, RecurringBillRequest request) {
        Category category = categoryRepository.findAccessibleById(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found or inaccessible"));
        User user = userRepository.getReferenceById(userId);

        RecurringBill bill = new RecurringBill();
        bill.setUser(user);
        bill.setCategory(category);
        bill.setTitle(request.title().trim());
        bill.setAmount(request.amount());
        bill.setFrequency(request.frequency());
        bill.setNextDueDate(request.nextDueDate());
        bill.setActive(request.active() == null || request.active());

        return RecurringBillResponse.from(billRepository.save(bill));
    }

    @Transactional
    public RecurringBillResponse update(Long userId, Long billId, RecurringBillRequest request) {
        RecurringBill bill = billRepository.findByIdAndUserId(billId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Recurring bill not found"));
        Category category = categoryRepository.findAccessibleById(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found or inaccessible"));

        bill.setCategory(category);
        bill.setTitle(request.title().trim());
        bill.setAmount(request.amount());
        bill.setFrequency(request.frequency());
        bill.setNextDueDate(request.nextDueDate());
        if (request.active() != null) {
            bill.setActive(request.active());
        }
        return RecurringBillResponse.from(billRepository.save(bill));
    }

    @Transactional
    public RecurringBillResponse toggleActive(Long userId, Long billId) {
        RecurringBill bill = billRepository.findByIdAndUserId(billId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Recurring bill not found"));
        bill.setActive(!bill.isActive());
        return RecurringBillResponse.from(billRepository.save(bill));
    }

    @Transactional
    public ExpenseResponse payNow(Long userId, Long billId) {
        RecurringBill bill = billRepository.findByIdAndUserId(billId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Recurring bill not found"));
        Expense saved = recordBillExpense(bill, LocalDate.now());
        bill.setLastProcessedDate(LocalDate.now());
        bill.setNextDueDate(advanceDueDate(bill.getNextDueDate(), bill.getFrequency()));
        billRepository.save(bill);
        return ExpenseResponse.from(saved);
    }

    @Transactional
    public void delete(Long userId, Long billId) {
        RecurringBill bill = billRepository.findByIdAndUserId(billId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Recurring bill not found"));
        billRepository.delete(bill);
    }

    @Scheduled(cron = "0 5 0 * * *")
    @Transactional
    public int processDueBills() {
        LocalDate today = LocalDate.now();
        List<RecurringBill> dueBills = billRepository.findByActiveTrueAndNextDueDateLessThanEqual(today);
        int processed = 0;
        for (RecurringBill bill : dueBills) {
            if (today.equals(bill.getLastProcessedDate())) {
                continue;
            }
            recordBillExpense(bill, bill.getNextDueDate());
            bill.setLastProcessedDate(today);
            bill.setNextDueDate(advanceDueDate(bill.getNextDueDate(), bill.getFrequency()));
            billRepository.save(bill);
            processed++;
        }
        return processed;
    }

    private Expense recordBillExpense(RecurringBill bill, LocalDate date) {
        Expense expense = new Expense();
        expense.setUser(bill.getUser());
        expense.setCategory(bill.getCategory());
        expense.setAmount(bill.getAmount());
        expense.setMerchant(bill.getTitle());
        expense.setDescription("Recurring bill (" + bill.getFrequency().name().toLowerCase() + ")");
        expense.setExpenseDate(date);
        expense.setPaymentMethod(PaymentMethod.NET_BANKING);
        expense.setSource(ExpenseSource.RECURRING);
        expense.setRawInput("RecurringBill#" + bill.getId());
        return expenseRepository.save(expense);
    }

    private LocalDate advanceDueDate(LocalDate current, BillingFrequency frequency) {
        return switch (frequency) {
            case WEEKLY -> current.plusWeeks(1);
            case MONTHLY -> current.plusMonths(1);
            case YEARLY -> current.plusYears(1);
        };
    }
}
