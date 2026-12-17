import {
  AlertCircle,
  CheckCircle2,
  LifeBuoy,
  Loader2,
  Send,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const CATEGORIES = [
  { value: 'APPLICATION_ISSUE', label: 'Application Issue' },
  { value: 'JOB_REPORT', label: 'Report a Job Listing' },
  { value: 'TECHNICAL_BUG', label: 'Technical / Resume Upload Issue' },
  { value: 'ACCOUNT_HELP', label: 'Account & Login Help' },
  { value: 'GENERAL', label: 'General Question' },
];

export default function CandidateSupportPage() {
  const [searchParams] = useSearchParams();
  const initialJobId = searchParams.get('jobId') || '';

  const [tickets, setTickets] = useState([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [form, setForm] = useState({
    category: initialJobId ? 'JOB_REPORT' : 'APPLICATION_ISSUE',
    subject: '',
    message: '',
    relatedJobId: initialJobId,
  });

  const loadTickets = useCallback(async () => {
    setLoading(true);
    try {
      const res = await recruitmentApi.listSupportTickets();
      setTickets(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load your support requests.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadTickets();
  }, [loadTickets]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (form.subject.trim().length < 3) {
      setError('Subject must be at least 3 characters.');
      return;
    }
    if (form.message.trim().length < 10) {
      setError('Please describe your issue in at least 10 characters.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        category: form.category,
        subject: form.subject.trim(),
        message: form.message.trim(),
        relatedJobId: form.relatedJobId ? Number(form.relatedJobId) : null,
      };
      await recruitmentApi.createSupportTicket(payload);
      setForm({ category: 'APPLICATION_ISSUE', subject: '', message: '', relatedJobId: '' });
      setSuccess('Support request submitted. Our support team will review your ticket.');
      await loadTickets();
    } catch (err) {
      setError(extractApiError(err, 'Unable to submit support request.').message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-5xl flex-1 space-y-8 px-4 py-10 sm:px-6 lg:px-8">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Help &amp; Support</h1>
          <p className="mt-1 text-sm text-slate-600">
            Contact support, report a problem with an application or job listing, and track your submitted requests.
          </p>
        </div>

        <section className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
              <LifeBuoy className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900">Submit a Support Request</h2>
              <p className="text-xs text-slate-500">
                Provide clear details so our team can assist you promptly.
              </p>
            </div>
          </div>

          {error && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {success && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{success}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} className="mt-6 space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-sm font-medium text-slate-700">Category</label>
                <select
                  value={form.category}
                  onChange={(e) => setForm((p) => ({ ...p, category: e.target.value }))}
                  className="mt-1.5 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                >
                  {CATEGORIES.map((c) => (
                    <option key={c.value} value={c.value}>
                      {c.label}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Related Job ID (optional)
                </label>
                <input
                  type="number"
                  min={1}
                  value={form.relatedJobId}
                  onChange={(e) => setForm((p) => ({ ...p, relatedJobId: e.target.value }))}
                  placeholder="e.g. 42"
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
              </div>
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Subject</label>
              <input
                type="text"
                required
                minLength={3}
                maxLength={160}
                value={form.subject}
                onChange={(e) => setForm((p) => ({ ...p, subject: e.target.value }))}
                placeholder="Brief summary of the issue"
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-slate-700">Message</label>
              <textarea
                rows={4}
                required
                minLength={10}
                maxLength={4000}
                value={form.message}
                onChange={(e) => setForm((p) => ({ ...p, message: e.target.value }))}
                placeholder="Describe what happened, steps to reproduce, or what help you need..."
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
              />
            </div>

            <div className="flex justify-end pt-2">
              <button
                type="submit"
                disabled={submitting}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:opacity-60"
              >
                {submitting ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <Send className="h-4 w-4" />
                )}
                {submitting ? 'Submitting...' : 'Submit Request'}
              </button>
            </div>
          </form>
        </section>

        <section className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <h2 className="text-lg font-bold text-slate-900">My Support Requests</h2>

          {loading ? (
            <div className="flex items-center justify-center py-10 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading requests...
            </div>
          ) : tickets.length === 0 ? (
            <p className="mt-4 text-sm text-slate-500">
              You have not submitted any support requests yet.
            </p>
          ) : (
            <div className="mt-5 space-y-4">
              {tickets.map((ticket) => (
                <div key={ticket.id} className="rounded-xl border border-slate-200 p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="font-semibold text-slate-900">{ticket.subject}</span>
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                        {formatEnumLabel(ticket.category)}
                      </span>
                    </div>
                    <span className="rounded-full border border-indigo-200 bg-indigo-50 px-2.5 py-0.5 text-xs font-semibold text-indigo-700">
                      {ticket.status}
                    </span>
                  </div>
                  <p className="mt-2 whitespace-pre-line text-sm text-slate-600">{ticket.message}</p>
                  <p className="mt-2 text-xs text-slate-400">
                    Ticket #{ticket.id} • Submitted {formatDateTime(ticket.createdAt)}
                    {ticket.relatedJobId ? ` • Job ID #${ticket.relatedJobId}` : ''}
                  </p>
                </div>
              ))}
            </div>
          )}
        </section>
      </main>

      <Footer />
    </div>
  );
}
