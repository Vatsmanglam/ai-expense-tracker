import { useCallback, useEffect, useState } from 'react';
import { AlertTriangle, PiggyBank, Plus, Trash2 } from 'lucide-react';
import { apiRequest, formatINR } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function BudgetsPage() {
  const { selectedMonth } = useAuth();
  const [budgets, setBudgets] = useState([]);
  const [categories, setCategories] = useState([]);
  const [categoryId, setCategoryId] = useState('');
  const [limitAmount, setLimitAmount] = useState('');
  const [saving, setSaving] = useState(false);

  const loadData = useCallback(async () => {
    const [bRes, cRes] = await Promise.all([
      apiRequest(`/api/budgets?month=${selectedMonth}`),
      apiRequest('/api/categories'),
    ]);
    setBudgets(bRes || []);
    setCategories(cRes || []);
    if (!categoryId && cRes?.length) {
      setCategoryId(String(cRes[0].id));
    }
  }, [selectedMonth, categoryId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSave = async (e) => {
    e.preventDefault();
    setSaving(true);
    try {
      await apiRequest('/api/budgets', {
        method: 'POST',
        body: {
          categoryId: Number(categoryId),
          monthYear: selectedMonth,
          limitAmount: Number(limitAmount),
        },
      });
      setLimitAmount('');
      await loadData();
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id) => {
    await apiRequest(`/api/budgets/${id}`, { method: 'DELETE' });
    await loadData();
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold text-white">Category Budgets ({selectedMonth})</h1>
        <p className="text-xs text-slate-400">Set monthly category caps and monitor live utilization</p>
      </div>

      {/* Add/Update Budget Form */}
      <form onSubmit={handleSave} className="glass-card p-5 flex flex-col sm:flex-row gap-3 items-end">
        <div className="flex-1 w-full">
          <label className="block text-xs text-slate-400 mb-1">Category</label>
          <select
            value={categoryId}
            onChange={(e) => setCategoryId(e.target.value)}
            className="input-dark"
          >
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </div>
        <div className="sm:w-52 w-full">
          <label className="block text-xs text-slate-400 mb-1">Monthly Limit (INR)</label>
          <input
            type="number"
            required
            min="1"
            step="1"
            placeholder="5000"
            value={limitAmount}
            onChange={(e) => setLimitAmount(e.target.value)}
            className="input-dark"
          />
        </div>
        <button type="submit" disabled={saving} className="btn-primary whitespace-nowrap w-full sm:w-auto">
          <Plus className="h-4 w-4" />
          {saving ? 'Saving...' : 'Set / Update Budget'}
        </button>
      </form>

      {/* Budget Cards */}
      {budgets.length === 0 ? (
        <div className="glass-card p-10 text-center space-y-2">
          <PiggyBank className="h-8 w-8 text-slate-500 mx-auto" />
          <p className="text-sm text-slate-300">No budgets configured for {selectedMonth}</p>
          <p className="text-xs text-slate-500">Add a category limit above to start tracking budget alerts.</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {budgets.map((b) => {
            const pct = Math.min(b.utilizationPct, 100);
            const barColor = b.overBudget
              ? 'bg-rose-500'
              : b.utilizationPct >= 75
              ? 'bg-amber-500'
              : 'bg-emerald-500';
            return (
              <div key={b.id} className="glass-card p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <span className="h-3 w-3 rounded-full" style={{ backgroundColor: b.categoryColor }} />
                    <h3 className="font-semibold text-white text-sm">{b.categoryName}</h3>
                  </div>
                  <button
                    onClick={() => handleDelete(b.id)}
                    className="p-1.5 rounded-lg text-slate-500 hover:text-rose-400 hover:bg-slate-800"
                    title="Delete budget"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>

                <div className="flex justify-between text-xs">
                  <span className="text-slate-400">
                    Spent: <strong className="text-slate-200">{formatINR(b.spentAmount)}</strong>
                  </span>
                  <span className="text-slate-400">
                    Limit: <strong className="text-slate-200">{formatINR(b.limitAmount)}</strong>
                  </span>
                </div>

                <div className="h-2.5 w-full rounded-full bg-slate-800 overflow-hidden">
                  <div className={`h-full rounded-full transition-all ${barColor}`} style={{ width: `${pct}%` }} />
                </div>

                <div className="flex items-center justify-between text-xs">
                  <span className={b.overBudget ? 'text-rose-400 font-medium flex items-center gap-1' : 'text-slate-400'}>
                    {b.overBudget && <AlertTriangle className="h-3.5 w-3.5" />}
                    {b.utilizationPct}% used
                  </span>
                  <span className={b.remainingAmount < 0 ? 'text-rose-400' : 'text-emerald-400'}>
                    {b.remainingAmount < 0
                      ? `Over by ${formatINR(Math.abs(b.remainingAmount))}`
                      : `${formatINR(b.remainingAmount)} left`}
                  </span>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
