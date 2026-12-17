import {
  AlertCircle,
  Award,
  BarChart3,
  Briefcase,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Loader2,
  Sparkles,
  TrendingUp,
  UserCheck,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { profileApi } from '../../api/profileApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDate, formatDateTime, getJobStatusBadge, getStageBadge } from '../../utils/formatters';

export default function RecruiterDashboard() {
  const { user, profilePicture, updateProfilePicture } = useAuth();
  const [profile, setProfile] = useState(null);
  const [jobs, setJobs] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [filters, setFilters] = useState({
    jobId: '',
    fromDate: '',
    toDate: '',
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    profileApi
      .getRecruiterProfile()
      .then((res) => {
        if (active) {
          setProfile(res?.data || null);
          if (res?.data?.profilePicture !== undefined) {
            updateProfilePicture(res.data.profilePicture || '');
          }
        }
      })
      .catch(() => {});
    recruitmentApi
      .listManagedJobs()
      .then((res) => {
        if (active) setJobs(res?.data || []);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, []);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getAnalytics(filters);
      setAnalytics(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load recruitment analytics.').message);
    } finally {
      setLoading(false);
    }
  }, [filters]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  const maxStageCount = Math.max(
    1,
    ...(analytics?.applicationsByStage || []).map((s) => Number(s.count || 0))
  );
  const maxTrendCount = Math.max(
    1,
    ...(analytics?.applicationsTrend || []).map((t) => Number(t.count || 0))
  );

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 p-8 text-white shadow-md">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
            <Link
              to="/recruiter/profile"
              title="Manage profile photo"
              className="flex h-16 w-16 shrink-0 items-center justify-center overflow-hidden rounded-full border-2 border-emerald-400/50 bg-emerald-500/20 text-lg font-bold text-white shadow-sm transition hover:border-white"
            >
              {profilePicture || profile?.profilePicture ? (
                <img
                  src={profilePicture || profile?.profilePicture}
                  alt={user?.fullName || 'Recruiter'}
                  className="h-full w-full object-cover"
                />
              ) : (
                (user?.fullName || 'R').slice(0, 2).toUpperCase()
              )}
            </Link>
            <div>
              <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-500/20 px-3 py-1 text-xs font-semibold text-emerald-200">
                Recruiter Workspace &amp; Analytics
              </span>
              <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                Welcome, {user?.fullName}
              </h1>
            </div>
          </div>
          <p className="mt-2 max-w-2xl text-sm text-slate-300">
            {profile?.company?.name ? (
              <>
                Hiring for <strong>{profile.company.name}</strong>
                {profile.jobTitle ? ` — ${profile.jobTitle}` : ''}.
              </>
            ) : (
              'Track open roles, pipeline conversion, hiring velocity, and candidate match quality.'
            )}
          </p>
          <div className="mt-6 flex flex-wrap gap-3">
            <Link
              to="/manage/jobs"
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-500"
            >
              <Briefcase className="h-4 w-4" />
              Manage Job Openings
            </Link>
            <Link
              to="/manage/applications"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Users className="h-4 w-4" />
              Applications Inbox
            </Link>
            <Link
              to="/manage/interviews"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Calendar className="h-4 w-4" />
              Manage Interviews
            </Link>
            <Link
              to="/manage/offers"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Award className="h-4 w-4" />
              Offers
            </Link>
            <Link
              to="/manage/onboarding"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <ClipboardCheck className="h-4 w-4" />
              Onboarding
            </Link>
            <Link
              to="/manage/reports"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <BarChart3 className="h-4 w-4" />
              Operational Reports
            </Link>
            <Link
              to="/recruiter/profile"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <UserCheck className="h-4 w-4" />
              Recruiter Profile
            </Link>
          </div>
        </div>

        {/* Analytics Filters */}
        <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-12">
            <div className="lg:col-span-5">
              <label className="block text-xs font-medium text-slate-500">Filter by Job</label>
              <select
                value={filters.jobId}
                onChange={(e) => setFilters((p) => ({ ...p, jobId: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
              >
                <option value="">All Managed Jobs</option>
                {jobs.map((j) => (
                  <option key={j.id} value={j.id}>
                    {j.title} ({j.status})
                  </option>
                ))}
              </select>
            </div>
            <div className="lg:col-span-3">
              <label className="block text-xs font-medium text-slate-500">Applied From</label>
              <input
                type="date"
                value={filters.fromDate}
                onChange={(e) => setFilters((p) => ({ ...p, fromDate: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="lg:col-span-3">
              <label className="block text-xs font-medium text-slate-500">Applied To</label>
              <input
                type="date"
                value={filters.toDate}
                onChange={(e) => setFilters((p) => ({ ...p, toDate: e.target.value }))}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex items-end lg:col-span-1">
              <button
                type="button"
                onClick={() => setFilters({ jobId: '', fromDate: '', toDate: '' })}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                Reset
              </button>
            </div>
          </div>
        </section>

        {error && (
          <div className="mt-6 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {loading ? (
          <div className="mt-6 flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading analytics report...
          </div>
        ) : analytics ? (
          <>
            {/* KPI Cards */}
            <div className="mt-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">Open Jobs</span>
                  <Briefcase className="h-4 w-4 text-indigo-600" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900">{analytics.openJobs}</p>
                <p className="mt-1 text-xs text-slate-500">
                  {analytics.totalJobs} total ({analytics.draftJobs} draft, {analytics.closedJobs}{' '}
                  closed)
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Applications
                  </span>
                  <Users className="h-4 w-4 text-indigo-600" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900">
                  {analytics.totalApplications}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {analytics.hiredCount} hired • {analytics.rejectedCount} rejected
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Avg. Time to Hire
                  </span>
                  <Clock className="h-4 w-4 text-emerald-600" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900">
                  {analytics.averageTimeToHireDays != null
                    ? `${analytics.averageTimeToHireDays}d`
                    : '—'}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {analytics.averageTimeToHireDays != null
                    ? 'From application to HIRED'
                    : 'No hires recorded in range'}
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between text-slate-500">
                  <span className="text-xs font-semibold uppercase tracking-wide">
                    Avg. Match Score
                  </span>
                  <Sparkles className="h-4 w-4 text-indigo-600" />
                </div>
                <p className="mt-2 text-3xl font-bold text-slate-900">
                  {analytics.averageMatchScore != null ? `${analytics.averageMatchScore}%` : '—'}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  Decision-support qualification average
                </p>
              </div>
            </div>

            {/* Stage Funnel & Daily Trend */}
            <div className="mt-8 grid gap-6 lg:grid-cols-12">
              <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-6">
                <div className="flex items-center gap-2 text-slate-900">
                  <BarChart3 className="h-5 w-5 text-indigo-600" />
                  <h2 className="text-base font-bold">Applications by Stage</h2>
                </div>

                {analytics.totalApplications === 0 ? (
                  <p className="mt-6 text-sm text-slate-500">
                    No applications in the selected filter range yet.
                  </p>
                ) : (
                  <div className="mt-5 space-y-3">
                    {analytics.applicationsByStage.map((item) => {
                      const pct = Math.round((Number(item.count) / maxStageCount) * 100);
                      return (
                        <div key={item.stage}>
                          <div className="flex items-center justify-between text-xs font-medium">
                            <span
                              className={`rounded-full border px-2.5 py-0.5 font-semibold ${getStageBadge(
                                item.stage
                              )}`}
                            >
                              {item.stage}
                            </span>
                            <span className="font-semibold text-slate-800">{item.count}</span>
                          </div>
                          <div className="mt-1.5 h-2 w-full overflow-hidden rounded-full bg-slate-100">
                            <div
                              className="h-full rounded-full bg-indigo-600"
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>

              <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-6">
                <div className="flex items-center gap-2 text-slate-900">
                  <TrendingUp className="h-5 w-5 text-indigo-600" />
                  <h2 className="text-base font-bold">Application Volume Trend</h2>
                </div>

                {analytics.applicationsTrend?.length === 0 ? (
                  <p className="mt-6 text-sm text-slate-500">
                    Not enough application activity to display a daily trend yet.
                  </p>
                ) : (
                  <div className="mt-5 space-y-2.5">
                    {analytics.applicationsTrend.map((point) => {
                      const pct = Math.round((Number(point.count) / maxTrendCount) * 100);
                      return (
                        <div key={point.date} className="flex items-center gap-3 text-xs">
                          <span className="w-24 shrink-0 text-slate-500">
                            {formatDate(point.date)}
                          </span>
                          <div className="h-2.5 flex-1 overflow-hidden rounded-full bg-slate-100">
                            <div
                              className="h-full rounded-full bg-emerald-500"
                              style={{ width: `${pct}%` }}
                            />
                          </div>
                          <span className="w-8 text-right font-semibold text-slate-800">
                            {point.count}
                          </span>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>
            </div>

            {/* Job Breakdown & Recent Activity */}
            <div className="mt-8 grid gap-6 lg:grid-cols-12">
              <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-7">
                <h2 className="text-base font-bold text-slate-900">Job Performance Breakdown</h2>
                {analytics.jobBreakdown?.length === 0 ? (
                  <p className="mt-4 text-sm text-slate-500">
                    Create a job opening in Manage Jobs to track pipeline metrics per role.
                  </p>
                ) : (
                  <div className="mt-4 overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                          <th className="py-2 pr-3">Job</th>
                          <th className="py-2 pr-3">Status</th>
                          <th className="py-2 pr-3 text-right">Apps</th>
                          <th className="py-2 pr-3 text-right">Hired</th>
                          <th className="py-2 text-right">Avg Match</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {analytics.jobBreakdown.map((item) => (
                          <tr key={item.jobId}>
                            <td className="py-2.5 pr-3">
                              <Link
                                to={`/manage/jobs/${item.jobId}/applications`}
                                className="font-medium text-indigo-600 hover:text-indigo-700"
                              >
                                {item.title}
                              </Link>
                            </td>
                            <td className="py-2.5 pr-3">
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getJobStatusBadge(
                                  item.status
                                )}`}
                              >
                                {item.status}
                              </span>
                            </td>
                            <td className="py-2.5 pr-3 text-right font-medium text-slate-800">
                              {item.applicationCount}
                            </td>
                            <td className="py-2.5 pr-3 text-right text-slate-700">
                              {item.hiredCount}
                            </td>
                            <td className="py-2.5 text-right text-slate-700">
                              {item.averageMatchScore != null ? `${item.averageMatchScore}%` : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>

              <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-5">
                <h2 className="text-base font-bold text-slate-900">Recent Pipeline Activity</h2>
                {analytics.recentActivity?.length === 0 ? (
                  <p className="mt-4 text-sm text-slate-500">No recent pipeline transitions.</p>
                ) : (
                  <ul className="mt-4 space-y-3">
                    {analytics.recentActivity.map((act, idx) => (
                      <li
                        key={`${act.applicationId}-${idx}`}
                        className="flex items-start gap-2.5 rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs"
                      >
                        <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0 text-indigo-600" />
                        <div>
                          <p className="font-semibold text-slate-900">
                            {act.candidateName} — {act.jobTitle}
                          </p>
                          <p className="text-slate-600">
                            {act.fromStatus ? `${act.fromStatus} → ${act.toStatus}` : act.toStatus}
                          </p>
                          <p className="mt-0.5 text-slate-400">{formatDateTime(act.changedAt)}</p>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            </div>
          </>
        ) : null}
      </main>

      <Footer />
    </div>
  );
}
