import { useCallback, useEffect, useState } from 'react';
import { Bot, Camera, Check, Send, Sparkles } from 'lucide-react';
import { apiRequest, formatINR } from '../api/client';
import { useAuth } from '../context/AuthContext';

const STARTER_PROMPTS = [
  'Is mahine mera sabse bada kharch kahan hua aur kaise save karun?',
  'Summarize my budget health and upcoming bills',
  'Where can I cut 15% of my monthly spending?',
];

export default function AiAssistantPage() {
  const { selectedMonth, aiStatus } = useAuth();
  const [insights, setInsights] = useState([]);
  const [generating, setGenerating] = useState(false);

  const [messages, setMessages] = useState([
    {
      role: 'assistant',
      text: 'Hi! Main FinWise AI hoon. Mujhse apne kharch, budgets, ya saving tips ke baare me kuch bhi poochhein!',
    },
  ]);
  const [question, setQuestion] = useState('');
  const [chatBusy, setChatBusy] = useState(false);

  const [receiptResult, setReceiptResult] = useState(null);
  const [receiptError, setReceiptError] = useState('');
  const [scanning, setScanning] = useState(false);

  const loadInsights = useCallback(async () => {
    const res = await apiRequest(`/api/ai/insights?month=${selectedMonth}`);
    setInsights(res || []);
  }, [selectedMonth]);

  useEffect(() => {
    loadInsights();
  }, [loadInsights]);

  const handleGenerateInsights = async () => {
    setGenerating(true);
    try {
      await apiRequest(`/api/ai/insights/generate?month=${selectedMonth}`, { method: 'POST' });
      await loadInsights();
    } finally {
      setGenerating(false);
    }
  };

  const handleMarkRead = async (id) => {
    await apiRequest(`/api/ai/insights/${id}/read`, { method: 'PATCH' });
    await loadInsights();
  };

  const sendChat = async (promptText) => {
    const q = (promptText ?? question).trim();
    if (!q) return;
    setMessages((prev) => [...prev, { role: 'user', text: q }]);
    if (!promptText) setQuestion('');
    setChatBusy(true);
    try {
      const res = await apiRequest('/api/ai/chat', {
        method: 'POST',
        body: { question: q, month: selectedMonth },
      });
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: res.answer, provider: res.usedProvider },
      ]);
    } catch (err) {
      setMessages((prev) => [...prev, { role: 'assistant', text: `Error: ${err.message}` }]);
    } finally {
      setChatBusy(false);
    }
  };

  const handleReceiptScan = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setScanning(true);
    setReceiptError('');
    setReceiptResult(null);
    const fd = new FormData();
    fd.append('image', file);
    fd.append('autoSave', 'true');
    try {
      const res = await apiRequest('/api/ai/scan-receipt', {
        method: 'POST',
        body: fd,
        isMultipart: true,
      });
      setReceiptResult(res);
    } catch (err) {
      setReceiptError(err.message);
    } finally {
      setScanning(false);
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-white flex items-center gap-2">
            <Bot className="h-5 w-5 text-indigo-400" />
            AI Financial Insights & Advisor ({selectedMonth})
          </h1>
          <p className="text-xs text-slate-400">
            Powered by {aiStatus.geminiConfigured ? `Google ${aiStatus.model}` : 'Smart Local Fallback (add GEMINI_API_KEY for full Gemini)'}
          </p>
        </div>

        <div className="flex flex-wrap gap-2.5">
          <label className="btn-secondary text-xs cursor-pointer">
            <Camera className="h-4 w-4 text-cyan-400" />
            {scanning ? 'Scanning Receipt...' : 'Scan Receipt Image'}
            <input type="file" accept="image/png,image/jpeg,image/webp" className="hidden" onChange={handleReceiptScan} />
          </label>
          <button onClick={handleGenerateInsights} disabled={generating} className="btn-primary text-xs">
            <Sparkles className="h-4 w-4" />
            {generating ? 'Analyzing...' : 'Generate Monthly Insights'}
          </button>
        </div>
      </div>

      {receiptError && (
        <div className="rounded-xl bg-amber-500/10 border border-amber-500/30 px-4 py-3 text-xs text-amber-200">
          {receiptError}
        </div>
      )}

      {receiptResult && (
        <div className="rounded-xl bg-emerald-500/10 border border-emerald-500/30 px-4 py-3 text-xs text-emerald-200">
          Receipt scanned &amp; saved: <strong>{receiptResult.merchant}</strong> —{' '}
          <strong>{formatINR(receiptResult.amount)}</strong> ({receiptResult.categoryName} on {receiptResult.expenseDate})
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Insights Panel */}
        <div className="glass-card p-5 space-y-4">
          <h2 className="text-sm font-semibold text-white">Saved Insights ({insights.length})</h2>
          {insights.length === 0 ? (
            <div className="py-12 text-center text-xs text-slate-500">
              Click &quot;Generate Monthly Insights&quot; to analyze your {selectedMonth} spending.
            </div>
          ) : (
            <div className="space-y-3 max-h-[460px] overflow-y-auto pr-1">
              {insights.map((ins) => {
                const badgeStyle =
                  ins.severity === 'CRITICAL'
                    ? 'bg-rose-500/15 text-rose-300 border-rose-500/30'
                    : ins.severity === 'WARNING'
                    ? 'bg-amber-500/15 text-amber-300 border-amber-500/30'
                    : 'bg-indigo-500/15 text-indigo-300 border-indigo-500/30';
                return (
                  <div
                    key={ins.id}
                    className={`p-4 rounded-xl border ${
                      ins.read ? 'bg-slate-950/40 border-slate-800/70 opacity-75' : 'bg-slate-950/80 border-slate-700'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <span className={`inline-block text-[10px] px-2 py-0.5 rounded-full border mb-1.5 ${badgeStyle}`}>
                          {ins.insightType} · {ins.severity}
                        </span>
                        <h3 className="text-sm font-semibold text-white">{ins.title}</h3>
                      </div>
                      {!ins.read && (
                        <button
                          onClick={() => handleMarkRead(ins.id)}
                          className="text-xs text-slate-400 hover:text-emerald-300 flex items-center gap-1"
                        >
                          <Check className="h-3.5 w-3.5" /> Read
                        </button>
                      )}
                    </div>
                    <p className="mt-1.5 text-xs text-slate-300 leading-relaxed">{ins.message}</p>
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Conversational Financial Chat */}
        <div className="glass-card p-5 flex flex-col h-[540px]">
          <h2 className="text-sm font-semibold text-white mb-3">Ask FinWise AI Chat</h2>

          <div className="flex flex-wrap gap-1.5 mb-3">
            {STARTER_PROMPTS.map((p) => (
              <button
                key={p}
                type="button"
                onClick={() => sendChat(p)}
                className="text-[11px] px-2.5 py-1 rounded-full bg-slate-800/80 hover:bg-slate-700 text-slate-300 border border-slate-700/70 transition"
              >
                {p}
              </button>
            ))}
          </div>

          <div className="flex-1 overflow-y-auto space-y-3 pr-1 mb-3">
            {messages.map((m, idx) => (
              <div key={idx} className={`flex ${m.role === 'user' ? 'justify-end' : 'justify-start'}`}>
                <div
                  className={`max-w-[85%] rounded-2xl px-4 py-2.5 text-xs whitespace-pre-line leading-relaxed ${
                    m.role === 'user'
                      ? 'bg-indigo-600 text-white'
                      : 'bg-slate-800/90 text-slate-200 border border-slate-700/70'
                  }`}
                >
                  {m.text}
                </div>
              </div>
            ))}
            {chatBusy && (
              <div className="text-xs text-slate-400 animate-pulse">FinWise AI is thinking...</div>
            )}
          </div>

          <form
            onSubmit={(e) => {
              e.preventDefault();
              sendChat();
            }}
            className="flex gap-2"
          >
            <input
              type="text"
              placeholder="Ask about your expenses, budgets, savings..."
              value={question}
              onChange={(e) => setQuestion(e.target.value)}
              className="input-dark flex-1"
            />
            <button type="submit" disabled={chatBusy || !question.trim()} className="btn-primary">
              <Send className="h-4 w-4" />
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}
