import { useCallback, useEffect, useState } from 'react';
import { CalendarClock, CheckCircle2, Pause, Play, Plus, Trash2 } from 'lucide-react';
import { apiRequest, formatINR } from '../api/client';

const FREQUENCIES = ['WEEKLY', 'MONTHLY', 'YEARLY'];

export default function BillsPage() {
  const [bills, setBills] = useState([]);
  const [categories, setCategories] = useState([]);
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [frequency, setFrequency] = useState('MONTHLY');
  const [nextDueDate, setNextDueDate] = useState(new Date().toISOString().slice(0, 10));
  const [message, setMessage] = useState(null);

  const loadData = useCallback(async () => {
    const [bRes, cRes] = await Promise.all([
      apiRequest('/api/bills'),
      apiRequest('/api/categories'),
    ]);
    setBills(bRes || []);
    setCategories(cRes || []);
    if (!categoryId && cRes?.length) {
      setCategoryId(String(cRes[0].id));
    }
  }, [categoryId]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreate = async (e) => {
    e.preventDefault();
    await apiRequest('/api/bills', {
      method: 'POST',
      body: {
        categoryId: Number(categoryId),
        title,
        amount: Number(amount),
        frequency,
        nextDueDate,
        active: true,
      },
    });
    setTitle('');
    setAmount('');
    setMessage('Recurring bill scheduled.');
    await loadData();
  };

  const handleToggle = async (id) => {
    await apiRequest(`/api/bills/${id}/toggle`, { method: 'PATCH' });
    await loadData();
  };

  const handlePayNow = async (bill) => {
    await apiRequest(`/api/bills/${bill.id}/pay-now`, { method: 'POST' });
    setMessage(`Paid ${bill.title} (${formatINR(bill.amount)}) and logged expense.`);
    await loadData();
  };

  const handleDelete = async (id) => {
    await apiRequest(`/api/bills/${id}`, { method: 'DELETE' });
    await loadData();
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold text-white">Recurring Bills & Subscriptions</h1>
        <p className="text-xs text-slate-400">
          Auto-tracks rent, Wi-Fi, OTT, and utility bills with daily scheduler + 1-click Pay Now
        </p>
      </div>

      {message && (
        <div className="rounded-xl bg-emerald-500/10 border border-emerald-500/30 px-4 py-2.5 text-xs text-emerald-300">
          {message}
        </div>
      )}

      <form onSubmit={handleCreate} className="glass-card p-5 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3 items-end">
        <div className="lg:col-span-2">
          <label className="block text-xs text-slate-400 mb-1">Bill Title</label>
          <input
            type="text"
            required
            placeholder="Netflix, Airtel Fiber, Rent..."
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            className="input-dark"
          />
        </div>
        <div>
          <label className="block text-xs text-slate-400 mb-1">Amount (INR)</label>
          <input
            type="number"
            required
            min="1"
            step="0.01"
            placeholder="999"
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            className="input-dark"
          />
        </div>
        <div>
          <label className="block text-xs text-slate-400 mb-1">Category</label>
          <select value={categoryId} onChange={(e) => setCategoryId(e.target.value)} className="input-dark">
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="block text-xs text-slate-400 mb-1">Frequency</label>
          <select value={frequency} onChange={(e) => setFrequency(e.target.value)} className="input-dark">
            {FREQUENCIES.map((f) => (
              <option key={f} value={f}>
                {f}
              </option>
            ))}
          </select>
        </div>
        <div className="flex gap-2">
          <div className="flex-1">
            <label className="block text-xs text-slate-400 mb-1">Next Due</label>
            <input
              type="date"
              required
              value={nextDueDate}
              onChange={(e) => setNextDueDate(e.target.value)}
              className="input-dark"
            />
          </div>
          <button type="submit" className="btn-primary self-end" title="Add Recurring Bill">
            <Plus className="h-4 w-4" />
          </button>
        </div>
      </form>

      {bills.length === 0 ? (
        <div className="glass-card p-10 text-center space-y-2">
          <CalendarClock className="h-8 w-8 text-slate-500 mx-auto" />
          <p className="text-sm text-slate-300">No recurring bills yet</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {bills.map((bill) => (
            <div key={bill.id} className="glass-card p-5 space-y-4">
              <div className="flex items-start justify-between">
                <div>
                  <h3 className="font-semibold text-white">{bill.title}</h3>
                  <p className="text-xs text-slate-400 mt-0.5">
                    {bill.categoryName} · {bill.frequency}
                  </p>
                </div>
                <span
                  className={`px-2.5 py-0.5 rounded-full text-[11px] font-medium ${
                    bill.active
                      ? 'bg-emerald-500/15 text-emerald-300 border border-emerald-500/30'
                      : 'bg-slate-800 text-slate-400'
                  }`}
                >
                  {bill.active ? 'Active' : 'Paused'}
                </span>
              </div>

              <div className="flex items-baseline justify-between">
                <p className="text-2xl font-bold text-white">{formatINR(bill.amount)}</p>
                <p className="text-xs text-slate-400">Next due: {bill.nextDueDate}</p>
              </div>

              <div className="flex items-center gap-2 pt-2 border-t border-slate-800">
                <button
                  onClick={() => handlePayNow(bill)}
                  className="btn-primary flex-1 text-xs py-2"
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  Pay Now
                </button>
                <button
                  onClick={() => handleToggle(bill.id)}
                  className="btn-secondary p-2"
                  title={bill.active ? 'Pause' : 'Resume'}
                >
                  {bill.active ? <Pause className="h-4 w-4" /> : <Play className="h-4 w-4" />}
                </button>
                <button
                  onClick={() => handleDelete(bill.id)}
                  className="btn-secondary p-2 text-rose-400 hover:bg-rose-500/10"
                  title="Delete"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
