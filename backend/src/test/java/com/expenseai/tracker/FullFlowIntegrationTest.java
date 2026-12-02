package com.expenseai.tracker;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FullFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void endToEndExpensesBudgetsBillsAnalyticsAndAiFlow() throws Exception {
        String regBody = """
            {
              "fullName": "Finance Tester",
              "email": "finance.flow@example.com",
              "password": "password123",
              "monthlyIncome": 80000
            }
            """;
        MvcResult reg = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(regBody))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(reg.getResponse().getContentAsString()).get("token").asString();

        MvcResult catsRes = mockMvc.perform(get("/api/categories")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode cats = objectMapper.readTree(catsRes.getResponse().getContentAsString());
        long foodCatId = cats.get(0).get("id").asLong();

        String today = LocalDate.now().toString();
        String currentMonth = YearMonth.now().toString();

        // 1. Create manual expense
        mockMvc.perform(post("/api/expenses")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "amount": 550.00,
                      "merchant": "Zomato",
                      "description": "Team lunch",
                      "expenseDate": "%s",
                      "paymentMethod": "UPI"
                    }
                    """.formatted(foodCatId, today)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.merchant").value("Zomato"));

        // 2. AI Natural Language expense parse + autoSave
        mockMvc.perform(post("/api/ai/parse-expense")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "text": "Uber ride 320 rs paid via UPI today",
                      "autoSave": true
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(320))
            .andExpect(jsonPath("$.savedExpense.id").isNumber());

        // 3. Budget upsert & check utilization
        mockMvc.perform(post("/api/budgets")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "monthYear": "%s",
                      "limitAmount": 400.00
                    }
                    """.formatted(foodCatId, currentMonth)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.overBudget").value(true));

        // 4. Recurring bill create & pay-now
        MvcResult billRes = mockMvc.perform(post("/api/bills")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "categoryId": %d,
                      "title": "Airtel Fiber",
                      "amount": 999.00,
                      "frequency": "MONTHLY",
                      "nextDueDate": "%s"
                    }
                    """.formatted(foodCatId, today)))
            .andExpect(status().isCreated())
            .andReturn();
        long billId = objectMapper.readTree(billRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/bills/" + billId + "/pay-now")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.source").value("RECURRING"));

        // 5. Analytics summary
        mockMvc.perform(get("/api/analytics/summary")
                .param("month", currentMonth)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.transactionCount").value(3))
            .andExpect(jsonPath("$.totalSpent").value(1869.00));

        // 6. AI Insights generate & AI Chat
        mockMvc.perform(post("/api/ai/insights/generate")
                .param("month", currentMonth)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.insights").isArray());

        mockMvc.perform(post("/api/ai/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "question": "How much did I spend this month?",
                      "month": "%s"
                    }
                    """.formatted(currentMonth)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.answer").isNotEmpty());
    }
}
