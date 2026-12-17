import {
  AlertCircle,
  ChevronLeft,
  ChevronRight,
  Clock,
  FileSearch,
  Loader2,
  Search,
  Shield,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { profileApi } from '../../api/profileApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime } from '../../utils/formatters';

const ENTITY_TYPES = [
  'USER',
  'SETTINGS',
  'JOB',
  'APPLICATION',
  'INTERVIEW',
  'HIRING_DECISION',
  'OFFER',
  'ONBOARDING',
];

export default function AdminAuditLogsPage() {
  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: 15,
    totalElements: 0,
    totalPages: 1,
  });
  const [entityType, setEntityType] = useState('');
  const [action, setAction] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLogs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await profileApi.listAuditLogs({
        entityType,
        action: action.trim().toUpperCase() || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
        q: search.trim() || undefined,
        page,
        size: 15,
      });
      if (res?.data) setPageData(res.data);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load audit history.').message);
    } finally {
      setLoading(false);
    }
  }, [entityType, action, fromDate, toDate, search, page]);

  useEffect(() => {
    loadLogs();
  }, [loadLogs]);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div>
          <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
            <Shield className="h-3.5 w-3.5" />
            Administrator Audit Trail
          </span>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
            System Audit History
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Tracks account role/status changes, configuration updates, job lifecycle actions,
            pipeline transitions, interviews, decisions, offers, and onboarding handoffs without
            recording secrets or resume text.
          </p>
        </div>

        {error && (
          <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {/* Filters */}
        <section className="mt-6 grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-6">
          <div className="relative lg:col-span-2">
            <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => {
                setPage(0);
                setSearch(e.target.value);
              }}
              placeholder="Search actor, summary, action, ID..."
              className="w-full rounded-xl border border-slate-200 py-2 pl-9 pr-3 text-sm"
            />
          </div>

          <select
            value={entityType}
            onChange={(e) => {
              setPage(0);
              setEntityType(e.target.value);
            }}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Record Types</option>
            {ENTITY_TYPES.map((et) => (
              <option key={et} value={et}>
                {et}
              </option>
            ))}
          </select>

          <input
            type="text"
            value={action}
            onChange={(e) => {
              setPage(0);
              setAction(e.target.value);
            }}
            placeholder="Action filter (e.g. OFFER_SENT)"
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm uppercase"
          />

          <input
            type="date"
            value={fromDate}
            onChange={(e) => {
              setPage(0);
              setFromDate(e.target.value);
            }}
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm"
            title="From date"
          />

          <input
            type="date"
            value={toDate}
            onChange={(e) => {
              setPage(0);
              setToDate(e.target.value);
            }}
            className="rounded-xl border border-slate-200 px-3 py-2 text-sm"
            title="To date"
          />
        </section>

        {loading ? (
          <div className="mt-12 flex items-center justify-center gap-2 text-slate-600">
            <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
            <span>Loading audit history...</span>
          </div>
        ) : pageData.items.length === 0 ? (
          <div className="mt-8 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
            <FileSearch className="mx-auto h-10 w-10 text-slate-300" />
            <h2 className="mt-3 text-base font-semibold text-slate-900">
              No matching audit records
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              Adjust your filters or perform an administrative or recruitment workflow action.
            </p>
          </div>
        ) : (
          <section className="mt-6 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-slate-200 bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <th className="px-4 py-3">Timestamp</th>
                    <th className="px-4 py-3">Actor</th>
                    <th className="px-4 py-3">Action</th>
                    <th className="px-4 py-3">Record</th>
                    <th className="px-4 py-3">Summary</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {pageData.items.map((item) => (
                    <tr key={item.id} className="hover:bg-slate-50/60">
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-500">
                        <span className="inline-flex items-center gap-1">
                          <Clock className="h-3.5 w-3.5 text-slate-400" />
                          {formatDateTime(item.createdAt)}
                        </span>
                      </td>
                      <td className="px-4 py-3 text-xs">
                        <p className="font-semibold text-slate-800">{item.actorName}</p>
                        <p className="text-slate-500">
                          {item.actorEmail} ({item.actorRole})
                        </p>
                      </td>
                      <td className="px-4 py-3">
                        <span className="rounded-full bg-indigo-50 px-2.5 py-0.5 font-mono text-[11px] font-semibold text-indigo-700">
                          {item.action}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3 text-xs text-slate-700">
                        {item.entityType}
                        {item.entityId != null ? ` #${item.entityId}` : ''}
                      </td>
                      <td className="px-4 py-3 text-xs text-slate-700">{item.summary}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Pagination */}
            <div className="flex items-center justify-between border-t border-slate-200 px-4 py-3 text-xs text-slate-600">
              <span>
                Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements} records)
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={pageData.page <= 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1 font-semibold hover:bg-slate-50 disabled:opacity-40"
                >
                  <ChevronLeft className="h-3.5 w-3.5" />
                  Prev
                </button>
                <button
                  type="button"
                  disabled={pageData.page + 1 >= pageData.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-3 py-1 font-semibold hover:bg-slate-50 disabled:opacity-40"
                >
                  Next
                  <ChevronRight className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </section>
        )}
      </main>

      <Footer />
    </div>
  );
}
