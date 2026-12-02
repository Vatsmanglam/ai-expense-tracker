import { useCallback, useEffect, useState } from 'react';
import { Download, Pencil, Plus, Search, Trash2, Upload, X } from 'lucide-react';
import { apiRequest, formatINR } from '../api/client';
import { useAuth } from '../context/AuthContext';

const PAYMENT_METHODS = ['UPI', 'CARD', 'CASH', 'NET_BANKING', 'OTHER'];

export default function ExpensesPage() {
  const { selectedMonth } = useAuth();
  const [expenses, setExpenses] = useState([]);
  const [categories, setCategories] = useState([]);
  const [search, setSearch] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [statusMsg, setStatusMsg] = useState(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({
    categoryId: '',
    amount: '',
    merchant: '',
    description: '',
    expenseDate: new Date().toISOString().slice(0, 10),
    paymentMethod: 'UPI',
  });

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const params = new URLSearchParams({
        month: selectedMonth,
        page: String(page),
        size: '15',
      });
      if (categoryId) params.set('categoryId', categoryId);
      if (search.trim()) params.set('search', search.trim());

      const [expRes, catRes] = await Promise.all([
        apiRequest(`/api/expenses?${params.toString()}`),
        apiRequest('/api/categories'),
      ]);
      setExpenses(expRes?.items || []);
      setTotalPages(expRes?.totalPages || 0);
      setCategories(catRes || []);
    } finally {
      setLoading(false);
    }
  }, [selectedMonth, categoryId, search, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openCreate = () => {
    setEditing(null);
    setForm({
      categoryId: categories[0]?.id ? String(categories[0].id) : '',
      amount: '',
      merchant: '',
      description: '',
      expenseDate: new Date().toISOString().slice(0, 10),
      paymentMethod: 'UPI',
    });
    setModalOpen(true);
  };

  const openEdit = (exp) => {
    setEditing(exp);
    setForm({
      categoryId: String(exp.categoryId),
      amount: String(exp.amount),
      merchant: exp.merchant || '',
      description: exp.description || '',
      expenseDate: exp.expenseDate,
      paymentMethod: exp.paymentMethod,
    });
    setModalOpen(true);
  };

  const handleSave = async (e) => {
    e.preventDefault();
    const payload = {
      categoryId: Number(form.categoryId),
      amount: Number(form.amount),
      merchant: form.merchant,
      description: form.description,
      expenseDate: form.expenseDate,
      paymentMethod: form.paymentMethod,
    };
    if (editing) {
      await apiRequest(`/api/expenses/${editing.id}`, { method: 'PUT', body: payload });
      setStatusMsg('Expense updated.');
    } else {
      await apiRequest('/api/expenses', { method: 'POST', body: payload });
      setStatusMsg('Expense added.');
    }
    setModalOpen(false);
    await loadData();
  };

  const handleDelete = async (id) => {
    await apiRequest(`/api/expenses/${id}`, { method: 'DELETE' });
    setStatusMsg('Expense deleted.');
    await loadData();
  };

  const handleCsvUpload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const formData = new FormData();
    formData.append('file', file);
    try {
      const res = await apiRequest('/api/expenses/import-csv', {
        method: 'POST',
        body: formData,
        isMultipart: true,
      });
      setStatusMsg(`Imported ${res.importedCount} row(s), skipped ${res.skippedCount}.`);
      await loadData();
    } catch (err) {
      setStatusMsg(err.message);
    } finally {
      e.target.value = '';
    }
  };

  const downloadSampleCsv = () => {
    const today = new Date().toISOString().slice(0, 10);
    const csv = `date,merchant,amount,description,category,paymentMethod\n${today},Swiggy,380,Lunch order,Food & Dining,UPI\n${today},Uber,240,Office commute,Transport,CARD\n`;
    const blob = new Blob([csv], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'sample-expenses.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-white">Expenses</h1>
          <p className="text-xs text-slate-400">Manage, filter, or bulk import transactions for {selectedMonth}</p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <button onClick={downloadSampleCsv} className="btn-secondary text-xs">
            <Download className="h-3.5 w-3.5" />
            Sample CSV
          </button>
          <label className="btn-secondary text-xs cursor-pointer">
            <Upload className="h-3.5 w-3.5" />
            Import CSV
            <input type="file" accept=".csv,text/csv" className="hidden" onChange={handleCsvUpload} />
          </label>
          <button onClick={openCreate} className="btn-primary text-xs">
            <Plus className="h-4 w-4" />
            Add Expense
          </button>
        </div>
      </div>

      {statusMsg && (
        <div className="rounded-xl bg-indigo-500/10 border border-indigo-500/30 px-4 py-2.5 text-xs text-indigo-200 flex items-center justify-between">
          <span>{statusMsg}</span>
          <button onClick={() => setStatusMsg(null)} className="text-indigo-300 hover:text-white">
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Filters */}
      <div className="glass-card p-4 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="h-4 w-4 text-slate-500 absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            placeholder="Search merchant or description..."
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            className="input-dark pl-11"
          />
        </div>
        <select
          value={categoryId}
          onChange={(e) => {
            setPage(0);
            setCategoryId(e.target.value);
          }}
          className="input-dark sm:w-56"
        >
          <option value="">All Categories</option>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </select>
      </div>

      {/* Table */}
      <div className="glass-card overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-slate-800 text-xs text-slate-400 bg-slate-900/60">
                <th className="py-3.5 px-4 font-medium">Date</th>
                <th className="py-3.5 px-4 font-medium">Merchant</th>
                <th className="py-3.5 px-4 font-medium">Category</th>
                <th className="py-3.5 px-4 font-medium">Method</th>
                <th className="py-3.5 px-4 font-medium">Source</th>
                <th className="py-3.5 px-4 font-medium text-right">Amount</th>
                <th className="py-3.5 px-4 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70 text-sm">
              {loading ? (
                <tr>
                  <td colSpan={7} className="py-8 text-center text-xs text-slate-500">
                    Loading expenses...
                  </td>
                </tr>
              ) : expenses.length === 0 ? (
                <tr>
                  <td colSpan={7} className="py-10 text-center text-xs text-slate-500">
                    No expenses found for {selectedMonth}.
                  </td>
                </tr>
              ) : (
                expenses.map((exp) => (
                  <tr key={exp.id} className="hover:bg-slate-800/30 transition">
                    <td className="py-3 px-4 text-xs text-slate-300 whitespace-nowrap">{exp.expenseDate}</td>
                    <td className="py-3 px-4">
                      <p className="font-medium text-white">{exp.merchant || '—'}</p>
                      {exp.description && <p className="text-xs text-slate-400 truncate max-w-xs">{exp.description}</p>}
                    </td>
                    <td className="py-3 px-4">
                      <span
                        className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-medium bg-slate-800 text-slate-200"
                      >
                        <span className="h-2 w-2 rounded-full" style={{ backgroundColor: exp.categoryColor }} />
                        {exp.categoryName}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-xs text-slate-300">{exp.paymentMethod}</td>
                    <td className="py-3 px-4 text-[11px] text-slate-400">{exp.source}</td>
                    <td className="py-3 px-4 text-right font-semibold text-white whitespace-nowrap">
                      {formatINR(exp.amount)}
                    </td>
                    <td className="py-3 px-4 text-right whitespace-nowrap">
                      <button
                        onClick={() => openEdit(exp)}
                        className="p-1.5 rounded-lg text-slate-400 hover:text-indigo-300 hover:bg-slate-800"
                        title="Edit"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                      <button
                        onClick={() => handleDelete(exp.id)}
                        className="p-1.5 rounded-lg text-slate-400 hover:text-rose-400 hover:bg-slate-800 ml-1"
                        title="Delete"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {totalPages > 1 && (
          <div className="px-4 py-3 border-t border-slate-800 flex items-center justify-between text-xs text-slate-400">
            <span>
              Page {page + 1} of {totalPages}
            </span>
            <div className="flex gap-2">
              <button
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                className="btn-secondary px-3 py-1.5 text-xs disabled:opacity-40"
              >
                Previous
              </button>
              <button
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="btn-secondary px-3 py-1.5 text-xs disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Add/Edit Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <form onSubmit={handleSave} className="glass-card w-full max-w-lg p-6 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-semibold text-white">
                {editing ? 'Edit Expense' : 'Add New Expense'}
              </h3>
              <button type="button" onClick={() => setModalOpen(false)} className="text-slate-400 hover:text-white">
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs text-slate-400 mb-1">Category</label>
                <select
                  required
                  value={form.categoryId}
                  onChange={(e) => setForm({ ...form, categoryId: e.target.value })}
                  className="input-dark"
                >
                  {categories.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Amount (INR)</label>
                <input
                  type="number"
                  required
                  min="0.01"
                  step="0.01"
                  value={form.amount}
                  onChange={(e) => setForm({ ...form, amount: e.target.value })}
                  className="input-dark"
                />
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Merchant</label>
                <input
                  type="text"
                  placeholder="Swiggy, Amazon..."
                  value={form.merchant}
                  onChange={(e) => setForm({ ...form, merchant: e.target.value })}
                  className="input-dark"
                />
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Date</label>
                <input
                  type="date"
                  required
                  value={form.expenseDate}
                  onChange={(e) => setForm({ ...form, expenseDate: e.target.value })}
                  className="input-dark"
                />
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Payment Method</label>
                <select
                  value={form.paymentMethod}
                  onChange={(e) => setForm({ ...form, paymentMethod: e.target.value })}
                  className="input-dark"
                >
                  {PAYMENT_METHODS.map((pm) => (
                    <option key={pm} value={pm}>
                      {pm}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Description</label>
                <input
                  type="text"
                  placeholder="Notes..."
                  value={form.description}
                  onChange={(e) => setForm({ ...form, description: e.target.value })}
                  className="input-dark"
                />
              </div>
            </div>

            <div className="flex justify-end gap-2 pt-2">
              <button type="button" onClick={() => setModalOpen(false)} className="btn-secondary">
                Cancel
              </button>
              <button type="submit" className="btn-primary">
                {editing ? 'Update Expense' : 'Save Expense'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
