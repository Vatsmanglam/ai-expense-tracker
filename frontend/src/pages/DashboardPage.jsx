import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  CartesianGrid,
  Cell,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  ArrowDownRight,
  ArrowUpRight,
  IndianRupee,
  Receipt,
  Sparkles,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import { apiRequest, formatINR } from '../api/client';
import { useAuth } from '../context/AuthContext';

export default function DashboardPage() {
  const { selectedMonth } = useAuth();
  const [summary, setSummary] = useState(null);
  const [recentExpenses, setRecentExpenses] = useState([]);
  const [insights, setInsights] = useState([]);
  const [quickText, setQuickText] = useState('');
  const [aiBusy, setAiBusy] = useState(false);
  const [quickFeedback, setQuickFeedback] = useState(null);
  const [loading, setLoading] = useState(true);

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    try {
      const [sumData, expData, insData] = await Promise.all([
        apiRequest(`/api/analytics/summary?month=${selectedMonth}`),
        apiRequest(`/api/expenses?month=${selectedMonth}&size=5`),
        apiRequest(`/api/ai/insights?month=${selectedMonth}`),
      ]);
      setSummary(sumData);
      setRecentExpenses(expData?.items || []);
      setInsights(insData || []);
    } finally {
      setLoading(false);
    }
  }, [selectedMonth]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleQuickAdd = async (e) => {
    e.preventDefault();
    if (!quickText.trim()) return;
    setAiBusy(true);
    setQuickFeedback(null);
    try {
      const res = await apiRequest('/api/ai/parse-expense', {
        method: 'POST',
        body: { text: quickText, autoSave: true },
      });
      setQuickFeedback({
        type: 'success',
        text: `Saved ${formatINR(res.amount)} at ${res.merchant} under ${res.categoryName} (${res.usedProvider})`,
      });
      setQuickText('');
      await loadDashboard();
    } catch (err) {
      setQuickFeedback({ type: 'error', text: err.message });
    } finally {
      setAiBusy(false);
    }
  };

  if (loading && !summary) {
    return (
      <div className="space-y-4">
        <div className="h-28 glass-card animate-pulse" />
        <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="h-32 glass-card animate-pulse" />
          ))}
        </div>
      </div>
    );
  }

  const momUp = (summary?.monthOverMonthChangePct ?? 0) > 0;

  return (
    <div className="space-y-6">
      {/* Quick AI Expense Bar */}
      <div className="glass-card p-5 bg-gradient-to-r from-indigo-950/70 via-slate-900/90 to-cyan-950/50 border-indigo-500/30">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-2 mb-3">
          <div>
            <h2 className="text-base font-semibold text-white flex items-center gap-2">
              <Sparkles className="h-4 w-4 text-indigo-400" />
              Quick AI Expense Entry
            </h2>
            <p className="text-xs text-slate-400">
              Type naturally like &quot;Swiggy se biryani 420 rs paid via UPI&quot; or &quot;Uber cab 280 yesterday&quot;
            </p>
          </div>
          <Link to="/ai-assistant" className="text-xs text-indigo-300 hover:text-indigo-200 underline">
            Scan Receipt / Ask AI Chat →
          </Link>
        </div>

        <form onSubmit={handleQuickAdd} className="flex flex-col sm:flex-row gap-3">
          <input
            type="text"
            value={quickText}
            onChange={(e) => setQuickText(e.target.value)}
            placeholder="e.g. Zomato dinner 640 rs via UPI today..."
            className="input-dark flex-1"
          />
          <button type="submit" disabled={aiBusy || !quickText.trim()} className="btn-primary whitespace-nowrap">
            <Sparkles className="h-4 w-4" />
            {aiBusy ? 'Parsing...' : 'Parse & Add Expense'}
          </button>
        </form>

        {quickFeedback && (
          <p
            className={`mt-2.5 text-xs ${
              quickFeedback.type === 'success' ? 'text-emerald-300' : 'text-rose-300'
            }`}
          >
            {quickFeedback.text}
          </p>
        )}
      </div>

      {/* KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="glass-card p-5">
          <div className="flex items-center justify-between text-slate-400 text-xs font-medium">
            <span>Total Spent ({selectedMonth})</span>
            <IndianRupee className="h-4 w-4 text-indigo-400" />
          </div>
          <p className="mt-2 text-2xl font-bold text-white">{formatINR(summary?.totalSpent)}</p>
          <div className="mt-2 flex items-center gap-1 text-xs">
            {momUp ? (
              <span className="inline-flex items-center text-rose-400">
                <ArrowUpRight className="h-3.5 w-3.5" />+{summary?.monthOverMonthChangePct}% vs last month
              </span>
            ) : (
              <span className="inline-flex items-center text-emerald-400">
                <ArrowDownRight className="h-3.5 w-3.5" />
                {summary?.monthOverMonthChangePct ?? 0}% vs last month
              </span>
            )}
          </div>
        </div>

        <div className="glass-card p-5">
          <div className="flex items-center justify-between text-slate-400 text-xs font-medium">
            <span>Transactions</span>
            <Receipt className="h-4 w-4 text-cyan-400" />
          </div>
          <p className="mt-2 text-2xl font-bold text-white">{summary?.transactionCount ?? 0}</p>
          <p className="mt-2 text-xs text-slate-400">
            Top category: <span className="text-slate-200">{summary?.topCategory || 'N/A'}</span>
          </p>
        </div>

        <div className="glass-card p-5">
          <div className="flex items-center justify-between text-slate-400 text-xs font-medium">
            <span>Avg Daily Spend</span>
            <TrendingUp className="h-4 w-4 text-amber-400" />
          </div>
          <p className="mt-2 text-2xl font-bold text-white">{formatINR(summary?.averageDailySpend)}</p>
          <p className="mt-2 text-xs text-slate-400">
            Prev month: {formatINR(summary?.previousMonthSpent)}
          </p>
        </div>

        <div className="glass-card p-5">
          <div className="flex items-center justify-between text-slate-400 text-xs font-medium">
            <span>Estimated Savings</span>
            <Wallet className="h-4 w-4 text-emerald-400" />
          </div>
          <p className="mt-2 text-2xl font-bold text-white">
            {summary?.estimatedSavings !== null && summary?.estimatedSavings !== undefined
              ? formatINR(summary.estimatedSavings)
              : 'Set Income'}
          </p>
          <p className="mt-2 text-xs text-slate-400">
            {summary?.monthlyIncome
              ? `Income: ${formatINR(summary.monthlyIncome)}`
              : 'Click profile in sidebar to add income'}
          </p>
        </div>
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="glass-card p-5 lg:col-span-2">
          <h3 className="text-sm font-semibold text-white mb-4">6-Month Spending Trend</h3>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={summary?.monthlyTrend || []}>
                <defs>
                  <linearGradient id="spendGradient" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#6366f1" stopOpacity={0.45} />
                    <stop offset="95%" stopColor="#6366f1" stopOpacity={0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                <XAxis dataKey="month" stroke="#94a3b8" fontSize={12} />
                <YAxis stroke="#94a3b8" fontSize={12} />
                <Tooltip
                  contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', borderRadius: '12px' }}
                  formatter={(val) => [formatINR(val), 'Spent']}
                />
                <Area type="monotone" dataKey="amount" stroke="#818cf8" strokeWidth={2.5} fill="url(#spendGradient)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </div>

        <div className="glass-card p-5">
          <h3 className="text-sm font-semibold text-white mb-4">Category Breakdown</h3>
          {summary?.categoryBreakdown?.length ? (
            <>
              <div className="h-44">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie
                      data={summary.categoryBreakdown}
                      dataKey="amount"
                      nameKey="categoryName"
                      innerRadius={45}
                      outerRadius={72}
                      paddingAngle={3}
                    >
                      {summary.categoryBreakdown.map((entry) => (
                        <Cell key={entry.categoryId} fill={entry.colorHex || '#6366f1'} />
                      ))}
                    </Pie>
                    <Tooltip
                      contentStyle={{ backgroundColor: '#0f172a', borderColor: '#334155', borderRadius: '12px' }}
                      formatter={(val) => formatINR(val)}
                    />
                  </PieChart>
                </ResponsiveContainer>
              </div>
              <div className="mt-3 space-y-2 max-h-28 overflow-y-auto pr-1">
                {summary.categoryBreakdown.map((c) => (
                  <div key={c.categoryId} className="flex items-center justify-between text-xs">
                    <span className="flex items-center gap-2 text-slate-300 truncate">
                      <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: c.colorHex }} />
                      {c.categoryName}
                    </span>
                    <span className="text-slate-200 font-medium">
                      {formatINR(c.amount)} ({c.percentage}%)
                    </span>
                  </div>
                ))}
              </div>
            </>
          ) : (
            <div className="h-56 flex items-center justify-center text-xs text-slate-500">
              No category expenses in {selectedMonth} yet.
            </div>
          )}
        </div>
      </div>

      {/* Bottom Row: Recent Expenses + AI Insights */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-5">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-white">Recent Expenses</h3>
            <Link to="/expenses" className="text-xs text-indigo-400 hover:text-indigo-300">
              View All →
            </Link>
          </div>
          {recentExpenses.length ? (
            <div className="divide-y divide-slate-800/70">
              {recentExpenses.map((e) => (
                <div key={e.id} className="py-3 flex items-center justify-between gap-3">
                  <div className="min-w-0">
                    <p className="text-sm font-medium text-white truncate">{e.merchant || e.categoryName}</p>
                    <p className="text-xs text-slate-400">
                      {e.expenseDate} · {e.categoryName} · {e.paymentMethod}
                    </p>
                  </div>
                  <span className="text-sm font-semibold text-slate-100 whitespace-nowrap">
                    {formatINR(e.amount)}
                  </span>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-xs text-slate-500 py-8 text-center">No expenses recorded for {selectedMonth}.</p>
          )}
        </div>

        <div className="glass-card p-5">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-white">Latest AI Insights</h3>
            <Link to="/ai-assistant" className="text-xs text-indigo-400 hover:text-indigo-300">
              Open AI Advisor →
            </Link>
          </div>
          {insights.length ? (
            <div className="space-y-3">
              {insights.slice(0, 3).map((ins) => (
                <div key={ins.id} className="p-3.5 rounded-xl bg-slate-950/60 border border-slate-800">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-indigo-300">{ins.title}</span>
                    <span className="text-[10px] px-2 py-0.5 rounded-full bg-slate-800 text-slate-300">
                      {ins.severity}
                    </span>
                  </div>
                  <p className="mt-1 text-xs text-slate-400">{ins.message}</p>
                </div>
              ))}
            </div>
          ) : (
            <div className="py-8 text-center space-y-3">
              <p className="text-xs text-slate-500">No AI insights generated for {selectedMonth} yet.</p>
              <Link to="/ai-assistant" className="btn-secondary text-xs">
                Generate Insights
              </Link>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
