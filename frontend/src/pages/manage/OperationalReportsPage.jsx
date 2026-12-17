import {
  AlertCircle,
  Award,
  BarChart3,
  Briefcase,
  CheckCircle2,
  Clock,
  Download,
  FileSpreadsheet,
  FileText,
  Loader2,
  TrendingUp,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDate, formatEnumLabel, getJobStatusBadge } from '../../utils/formatters';

export default function OperationalReportsPage() {
  const { user } = useAuth();
  const isCompanyAdmin = user?.role === 'COMPANY_ADMIN';
  const isSuperAdmin = user?.role === 'SUPER_ADMIN' || user?.role === 'ADMIN';

  const [jobs, setJobs] = useState([]);
  const [report, setReport] = useState(null);
  const [jobIdFilter, setJobIdFilter] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [exportScope, setExportScope] = useState('filtered');
  const [exportingFormat, setExportingFormat] = useState('');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    recruitmentApi
      .listManagedJobs()
      .then((res) => setJobs(res?.data || []))
      .catch(() => {});
  }, []);

  const loadReport = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getOperationalReport({
        jobId: jobIdFilter || undefined,
        fromDate: fromDate || undefined,
        toDate: toDate || undefined,
      });
      setReport(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load operational report.').message);
    } finally {
      setLoading(false);
    }
  }, [jobIdFilter, fromDate, toDate]);

  useEffect(() => {
    loadReport();
  }, [loadReport]);

  const maxStageCount = Math.max(
    1,
    ...(report?.pipelineVolume || []).map((item) => Number(item.count || 0))
  );

  const handleExport = async (format) => {
    if (!isCompanyAdmin && !isSuperAdmin) return;
    setError('');
    setNotice('');
    setExportingFormat(format);
    try {
      const { blob, filename } = isSuperAdmin
        ? await recruitmentApi.exportPlatformAnalytics({
            format,
            scope: exportScope,
            jobId: jobIdFilter || undefined,
            fromDate: fromDate || undefined,
            toDate: toDate || undefined,
          })
        : await recruitmentApi.exportCompanyAnalytics({
            format,
            jobId: jobIdFilter || undefined,
            fromDate: fromDate || undefined,
            toDate: toDate || undefined,
          });
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      window.URL.revokeObjectURL(url);
      setNotice(`Exported ${format.toUpperCase()} analytics report (${filename}).`);
    } catch (err) {
      let msg = extractApiError(err, 'Unable to export analytics report.').message;
      if (err?.response?.data instanceof Blob) {
        try {
          const text = await err.response.data.text();
          const parsed = JSON.parse(text);
          if (parsed?.message) msg = parsed.message;
        } catch {
          // keep fallback message
        }
      }
      setError(msg);
    } finally {
      setExportingFormat('');
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
          <div>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-100 px-3 py-1 text-xs font-semibold text-indigo-800">
              <BarChart3 className="h-3.5 w-3.5" />
              {report?.scopeLabel || 'Operational Reporting'}
            </span>
            <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
              Recruitment Operational Reports
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Pipeline volume, stage dwell times, time to hire, offer acceptance rates, and job
              activity scoped to your role permissions.
            </p>
          </div>
          {(isCompanyAdmin || isSuperAdmin) && (
            <div className="flex flex-wrap items-center gap-2">
              {isSuperAdmin && (
                <select
                  value={exportScope}
                  onChange={(e) => setExportScope(e.target.value)}
                  aria-label="Export scope"
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-medium text-slate-700 focus:border-indigo-500 focus:outline-none"
                >
                  <option value="filtered">Filtered Results</option>
                  <option value="all">All Platform Data</option>
                </select>
              )}
              <button
                type="button"
                disabled={Boolean(exportingFormat) || loading}
                onClick={() => handleExport('csv')}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 disabled:opacity-50"
              >
                {exportingFormat === 'csv' ? (
                  <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
                ) : (
                  <Download className="h-4 w-4 text-slate-600" />
                )}
                Export CSV
              </button>
              <button
                type="button"
                disabled={Boolean(exportingFormat) || loading}
                onClick={() => handleExport('xlsx')}
                className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white shadow-sm transition hover:bg-indigo-700 disabled:opacity-50"
              >
                {exportingFormat === 'xlsx' ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <FileSpreadsheet className="h-4 w-4" />
                )}
                Export Excel
              </button>
              {isSuperAdmin && (
                <button
                  type="button"
                  disabled={Boolean(exportingFormat) || loading}
                  onClick={() => handleExport('pdf')}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-slate-800 px-3.5 py-2 text-xs font-semibold text-white shadow-sm transition hover:bg-slate-900 disabled:opacity-50"
                >
                  {exportingFormat === 'pdf' ? (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  ) : (
                    <FileText className="h-4 w-4" />
                  )}
                  Export PDF
                </button>
              )}
            </div>
          )}
        </div>

        {notice && (
          <div
            role="status"
            className="mt-4 flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800"
          >
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{notice}</span>
          </div>
        )}

        {/* Filters */}
        <section className="mt-6 flex flex-wrap items-end gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="min-w-[220px] flex-1">
            <label className="block text-xs font-medium text-slate-600">Filter by Job</label>
            <select
              value={jobIdFilter}
              onChange={(e) => setJobIdFilter(e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
            >
              <option value="">All Authorized Jobs</option>
              {jobs.map((job) => (
                <option key={job.id} value={job.id}>
                  {job.title} ({job.status})
                </option>
              ))}
            </select>
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">From Date</label>
            <input
              type="date"
              value={fromDate}
              onChange={(e) => setFromDate(e.target.value)}
              className="mt-1 rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600">To Date</label>
            <input
              type="date"
              value={toDate}
              onChange={(e) => setToDate(e.target.value)}
              className="mt-1 rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          {(jobIdFilter || fromDate || toDate) && (
            <button
              type="button"
              onClick={() => {
                setJobIdFilter('');
                setFromDate('');
                setToDate('');
              }}
              className="rounded-xl border border-slate-200 px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
            >
              Reset
            </button>
          )}
        </section>

        {error && (
          <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {loading || !report ? (
          <div className="mt-12 flex items-center justify-center gap-2 text-slate-600">
            <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
            <span>Calculating operational report...</span>
          </div>
        ) : (
          <div className="mt-8 space-y-8">
            {/* Summary Cards */}
            <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Jobs in Scope
                  </span>
                  <Briefcase className="h-4 w-4 text-indigo-600" />
                </div>
                <p className="mt-2 text-2xl font-bold text-slate-900">{report.totalJobsInScope}</p>
                <p className="mt-1 text-xs text-slate-500">
                  {report.openJobsInScope} currently open
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Pipeline Volume
                  </span>
                  <Users className="h-4 w-4 text-sky-600" />
                </div>
                <p className="mt-2 text-2xl font-bold text-slate-900">{report.totalApplications}</p>
                <p className="mt-1 text-xs text-slate-500">
                  {report.timeToHire.totalHiredApplications} hired applications
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Time to Hire
                  </span>
                  <Clock className="h-4 w-4 text-amber-600" />
                </div>
                <p className="mt-2 text-2xl font-bold text-slate-900">
                  {report.timeToHire.averageDays != null
                    ? `${report.timeToHire.averageDays} days`
                    : '—'}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {report.timeToHire.measuredHires > 0
                    ? `Median ${report.timeToHire.medianDays}d (${report.timeToHire.minDays}d–${report.timeToHire.maxDays}d)`
                    : 'No completed hires with timestamps'}
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Offer Acceptance
                  </span>
                  <Award className="h-4 w-4 text-emerald-600" />
                </div>
                <p className="mt-2 text-2xl font-bold text-slate-900">
                  {report.offers.acceptanceRateRespondedPercent != null
                    ? `${report.offers.acceptanceRateRespondedPercent}%`
                    : '—'}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {report.offers.acceptedCount} accepted / {report.offers.respondedCount} responded
                  ({report.offers.issuedCount} issued)
                </p>
              </div>
            </section>

            {/* Pipeline Volume & Time in Stage */}
            <section className="grid gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
                  <TrendingUp className="h-4 w-4 text-indigo-600" />
                  Pipeline Volume by Stage
                </h2>
                <div className="mt-4 space-y-3">
                  {report.pipelineVolume.map((item) => (
                    <div key={item.stage}>
                      <div className="flex items-center justify-between text-xs font-medium text-slate-700">
                        <span>{item.stage}</span>
                        <span>
                          {item.count} ({item.percentageOfTotal}%)
                        </span>
                      </div>
                      <div className="mt-1 h-2.5 overflow-hidden rounded-full bg-slate-100">
                        <div
                          className="h-full rounded-full bg-indigo-600"
                          style={{
                            width: `${Math.max(item.count > 0 ? 6 : 0, (item.count / maxStageCount) * 100)}%`,
                          }}
                        />
                      </div>
                    </div>
                  ))}
                </div>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="flex items-center gap-2 text-base font-semibold text-slate-900">
                  <Clock className="h-4 w-4 text-amber-600" />
                  Average Time in Stage
                </h2>
                <p className="mt-1 text-xs text-slate-500">
                  Measured across completed stage exits (handles incomplete or open stages safely).
                </p>
                <div className="mt-4 overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2 pr-3 font-semibold">Stage</th>
                        <th className="py-2 pr-3 font-semibold">Exits</th>
                        <th className="py-2 pr-3 font-semibold">Avg Days</th>
                        <th className="py-2 font-semibold">Min / Max</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {report.timeInStage.map((row) => (
                        <tr key={row.stage}>
                          <td className="py-2.5 pr-3 font-semibold text-slate-800">{row.stage}</td>
                          <td className="py-2.5 pr-3 text-slate-600">{row.completedTransitions}</td>
                          <td className="py-2.5 pr-3 text-slate-800">
                            {row.averageDays != null ? `${row.averageDays}d` : '—'}
                          </td>
                          <td className="py-2.5 text-slate-500">
                            {row.minDays != null ? `${row.minDays}d / ${row.maxDays}d` : '—'}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </section>

            {/* Offer Breakdown */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-semibold text-slate-900">Offer Status Breakdown</h2>
              <p className="mt-1 text-xs text-slate-500">
                Responded acceptance rate = accepted / (accepted + declined). Overall issued
                acceptance rate = accepted / all sent+finalized offers (
                {report.offers.acceptanceRateIssuedPercent != null
                  ? `${report.offers.acceptanceRateIssuedPercent}%`
                  : '—'}
                ).
              </p>
              <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-6">
                {[
                  ['Draft', report.offers.draftCount],
                  ['Sent / Pending', report.offers.sentPendingCount],
                  ['Accepted', report.offers.acceptedCount],
                  ['Declined', report.offers.declinedCount],
                  ['Expired', report.offers.expiredCount],
                  ['Withdrawn', report.offers.withdrawnCount],
                ].map(([label, val]) => (
                  <div
                    key={label}
                    className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-center"
                  >
                    <p className="text-xs font-medium text-slate-500">{label}</p>
                    <p className="mt-1 text-xl font-bold text-slate-900">{val}</p>
                  </div>
                ))}
              </div>
            </section>

            {/* Job Activity Table */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-semibold text-slate-900">Job Activity Summary</h2>
              {report.jobActivity.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No jobs match the selected scope.</p>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="w-full text-left text-xs">
                    <thead>
                      <tr className="border-b border-slate-200 text-slate-500">
                        <th className="py-2.5 pr-3 font-semibold">Job Opening</th>
                        <th className="py-2.5 pr-3 font-semibold">Status</th>
                        <th className="py-2.5 pr-3 font-semibold">Days Open</th>
                        <th className="py-2.5 pr-3 font-semibold">Applications</th>
                        <th className="py-2.5 pr-3 font-semibold">Active</th>
                        <th className="py-2.5 pr-3 font-semibold">Interviews</th>
                        <th className="py-2.5 pr-3 font-semibold">Offers (Acc/Iss)</th>
                        <th className="py-2.5 font-semibold">Hired</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {report.jobActivity.map((job) => (
                        <tr key={job.jobId} className="hover:bg-slate-50/70">
                          <td className="py-3 pr-3">
                            <Link
                              to={`/manage/jobs/${job.jobId}/applications`}
                              className="font-semibold text-indigo-600 hover:underline"
                            >
                              {job.title}
                            </Link>
                            <p className="text-[11px] text-slate-500">
                              {job.companyName} • Created {formatDate(job.createdAt)}
                            </p>
                          </td>
                          <td className="py-3 pr-3">
                            <span
                              className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getJobStatusBadge(
                                job.status,
                              )}`}
                            >
                              {formatEnumLabel(job.status)}
                            </span>
                          </td>
                          <td className="py-3 pr-3 text-slate-700">
                            {job.daysOpen != null ? `${job.daysOpen}d` : '—'}
                          </td>
                          <td className="py-3 pr-3 font-semibold text-slate-900">
                            {job.applicationsCount}
                          </td>
                          <td className="py-3 pr-3 text-slate-700">{job.activePipelineCount}</td>
                          <td className="py-3 pr-3 text-slate-700">{job.interviewsCount}</td>
                          <td className="py-3 pr-3 text-slate-700">
                            {job.offersAcceptedCount} / {job.offersIssuedCount}
                          </td>
                          <td className="py-3 font-semibold text-emerald-700">{job.hiredCount}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
