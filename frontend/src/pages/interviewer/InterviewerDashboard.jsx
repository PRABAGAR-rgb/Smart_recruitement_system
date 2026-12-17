import {
  AlertCircle,
  ArrowRight,
  Bell,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Loader2,
  MapPin,
  Search,
  Sparkles,
  UserCheck,
  Video,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, formatEnumLabel, getInterviewStatusBadge } from '../../utils/formatters';
import { getEvaluationBadgeInfo } from '../../utils/interviewerHelpers';

export default function InterviewerDashboard() {
  const { user, profilePicture } = useAuth();
  const [dashboard, setDashboard] = useState(null);
  const [interviews, setInterviews] = useState([]);
  const [filters, setFilters] = useState({
    q: '',
    status: '',
    interviewType: '',
    date: '',
  });
  const [loading, setLoading] = useState(true);
  const [filtering, setFiltering] = useState(false);
  const [error, setError] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [dashRes, listRes] = await Promise.all([
        recruitmentApi.getInterviewerDashboard(),
        recruitmentApi.listAssignedInterviews(),
      ]);
      setDashboard(dashRes?.data || null);
      setInterviews(listRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load interviewer dashboard.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleApplyFilters = async (e) => {
    e?.preventDefault?.();
    setFiltering(true);
    setError('');
    try {
      const res = await recruitmentApi.listAssignedInterviews(filters);
      setInterviews(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to filter assigned interviews.').message);
    } finally {
      setFiltering(false);
    }
  };

  const handleClearFilters = async () => {
    const empty = { q: '', status: '', interviewType: '', date: '' };
    setFilters(empty);
    setFiltering(true);
    try {
      const res = await recruitmentApi.listAssignedInterviews(empty);
      setInterviews(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load assigned interviews.').message);
    } finally {
      setFiltering(false);
    }
  };

  const statCards = [
    {
      label: 'Total Assigned Interviews',
      value: dashboard?.totalAssigned ?? 0,
      icon: Calendar,
      tone: 'bg-indigo-50 text-indigo-600',
    },
    {
      label: 'Upcoming Interviews',
      value: dashboard?.upcomingCount ?? 0,
      icon: Clock,
      tone: 'bg-sky-50 text-sky-600',
    },
    {
      label: 'Completed Interviews',
      value: dashboard?.completedCount ?? 0,
      icon: CheckCircle2,
      tone: 'bg-emerald-50 text-emerald-600',
    },
    {
      label: 'Pending Feedback',
      value: dashboard?.pendingFeedbackCount ?? 0,
      icon: ClipboardCheck,
      tone: 'bg-amber-50 text-amber-700',
    },
  ];

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 space-y-8 px-4 py-10 sm:px-6 lg:px-8">
        {/* Hero */}
        <section className="rounded-2xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 p-8 text-white shadow-md">
          <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-center">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
              <Link
                to="/interviewer/profile"
                title="Manage interviewer profile"
                className="flex h-16 w-16 shrink-0 items-center justify-center overflow-hidden rounded-full border-2 border-violet-400/50 bg-violet-500/20 text-lg font-bold text-white shadow-sm transition hover:border-white"
              >
                {profilePicture ? (
                  <img
                    src={profilePicture}
                    alt={user?.fullName || 'Interviewer'}
                    className="h-full w-full object-cover"
                  />
                ) : (
                  (user?.fullName || 'IN').slice(0, 2).toUpperCase()
                )}
              </Link>
              <div>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-violet-500/20 px-3 py-1 text-xs font-semibold text-violet-200">
                  Interviewer Workspace
                </span>
                <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                  Welcome, {user?.fullName}
                </h1>
                <p className="mt-1 max-w-2xl text-sm text-slate-300">
                  Review your scheduled rounds, inspect candidate resumes &amp; job skills, and
                  submit structured interview scorecards.
                </p>
              </div>
            </div>

            <div className="flex flex-wrap gap-2.5">
              <Link
                to="/interviewer/interviews"
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-500"
              >
                <Calendar className="h-4 w-4" />
                My Interviews
              </Link>
              <Link
                to="/interviewer/profile"
                className="inline-flex items-center gap-2 rounded-xl border border-white/20 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
              >
                <UserCheck className="h-4 w-4" />
                Profile
              </Link>
              <Link
                to="/notifications"
                className="inline-flex items-center gap-2 rounded-xl border border-white/20 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
              >
                <Bell className="h-4 w-4" />
                Notifications
              </Link>
            </div>
          </div>
        </section>

        {error && (
          <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {loading ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading interviewer workspace...
          </div>
        ) : (
          <>
            {/* KPI Cards */}
            <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {statCards.map((card) => {
                const Icon = card.icon;
                return (
                  <div
                    key={card.label}
                    className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                        {card.label}
                      </span>
                      <span className={`rounded-xl p-2 ${card.tone}`}>
                        <Icon className="h-4 w-4" />
                      </span>
                    </div>
                    <p className="mt-3 text-3xl font-bold text-slate-900">{card.value}</p>
                  </div>
                );
              })}
            </section>

            {/* Today's Schedule + Recent Activities */}
            <section className="grid gap-6 lg:grid-cols-12">
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-7">
                <div className="flex items-center justify-between">
                  <div>
                    <h2 className="text-base font-bold text-slate-900">
                      Today&apos;s Interview Schedule
                    </h2>
                    <p className="text-xs text-slate-500">
                      Interviews scheduled for today in each session&apos;s time zone
                    </p>
                  </div>
                  <Link
                    to="/interviewer/interviews"
                    className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                  >
                    View all &rarr;
                  </Link>
                </div>

                {!dashboard?.todaysInterviews?.length ? (
                  <div className="mt-5 rounded-xl border border-dashed border-slate-200 bg-slate-50 px-4 py-8 text-center">
                    <Calendar className="mx-auto h-8 w-8 text-slate-300" />
                    <p className="mt-2 text-sm font-medium text-slate-700">
                      No interviews scheduled for today
                    </p>
                    <p className="text-xs text-slate-500">
                      Check your upcoming assigned interviews below.
                    </p>
                  </div>
                ) : (
                  <div className="mt-4 space-y-3">
                    {dashboard.todaysInterviews.map((iv) => {
                      const evalInfo = getEvaluationBadgeInfo(iv, user?.id);
                      return (
                        <div
                          key={iv.id}
                          className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-4 sm:flex-row sm:items-center"
                        >
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-semibold text-slate-900">
                                {iv.candidateName}
                              </span>
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getInterviewStatusBadge(
                                  iv.status
                                )}`}
                              >
                                {formatEnumLabel(iv.status)}
                              </span>
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${evalInfo.classes}`}
                              >
                                {evalInfo.label}
                              </span>
                            </div>
                            <p className="mt-1 text-xs text-slate-600">
                              {iv.title} ({formatEnumLabel(iv.roundType)}) • {iv.jobTitle}
                            </p>
                            <p className="mt-1 text-xs text-slate-500">{iv.scheduledDisplay}</p>
                          </div>

                          <div className="flex shrink-0 items-center gap-2">
                            <Link
                              to={`/interviewer/interviews/${iv.id}`}
                              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                            >
                              Details
                            </Link>
                            <Link
                              to={`/interviewer/interviews/${iv.id}/evaluate`}
                              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                            >
                              Evaluate
                            </Link>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-5">
                <h2 className="text-base font-bold text-slate-900">Recent Interview Activities</h2>
                <p className="text-xs text-slate-500">
                  Latest scheduling updates and scorecard submissions
                </p>

                {!dashboard?.recentActivities?.length ? (
                  <div className="mt-5 rounded-xl border border-dashed border-slate-200 bg-slate-50 px-4 py-8 text-center">
                    <Sparkles className="mx-auto h-8 w-8 text-slate-300" />
                    <p className="mt-2 text-sm font-medium text-slate-700">No recent activity</p>
                  </div>
                ) : (
                  <div className="mt-4 space-y-3">
                    {dashboard.recentActivities.slice(0, 6).map((act, idx) => (
                      <Link
                        key={`${act.interviewId}-${act.action}-${idx}`}
                        to={`/interviewer/interviews/${act.interviewId}`}
                        className="block rounded-xl border border-slate-100 bg-slate-50/70 p-3 text-xs transition hover:border-indigo-200 hover:bg-indigo-50/30"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-semibold text-slate-900">
                            {act.candidateName} — {act.jobTitle}
                          </span>
                          <span className="rounded-md bg-white px-2 py-0.5 text-[10px] font-semibold text-indigo-700 shadow-2xs">
                            {formatEnumLabel(act.action)}
                          </span>
                        </div>
                        <p className="mt-1 text-slate-600">{act.detail}</p>
                        <p className="mt-1 text-[11px] text-slate-400">
                          By {act.actorName} • {formatDateTime(act.occurredAt)}
                        </p>
                      </Link>
                    ))}
                  </div>
                )}
              </div>
            </section>

            {/* Search & Filters + Assigned Interviews */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-bold text-slate-900">Assigned Interviews</h2>
                  <p className="text-xs text-slate-500">
                    Search by candidate name or job position, or filter by date, status, and mode
                  </p>
                </div>
                <Link
                  to="/interviewer/interviews"
                  className="inline-flex items-center gap-1 text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                >
                  Open full interviews view
                  <ArrowRight className="h-3.5 w-3.5" />
                </Link>
              </div>

              <form
                onSubmit={handleApplyFilters}
                className="mt-4 grid gap-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5 sm:grid-cols-2 lg:grid-cols-12"
              >
                <div className="flex items-center gap-2 rounded-lg border border-slate-200 bg-white px-3 py-2 lg:col-span-4">
                  <Search className="h-4 w-4 text-slate-400" />
                  <input
                    type="text"
                    value={filters.q}
                    onChange={(e) => setFilters((p) => ({ ...p, q: e.target.value }))}
                    placeholder="Candidate name, job position..."
                    className="w-full bg-transparent text-sm focus:outline-none"
                  />
                </div>
                <input
                  type="date"
                  value={filters.date}
                  onChange={(e) => setFilters((p) => ({ ...p, date: e.target.value }))}
                  className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
                />
                <select
                  value={filters.status}
                  onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value }))}
                  className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
                >
                  <option value="">All Statuses</option>
                  <option value="SCHEDULED">Scheduled</option>
                  <option value="IN_PROGRESS">In Progress</option>
                  <option value="RESCHEDULED">Rescheduled</option>
                  <option value="COMPLETED">Completed</option>
                  <option value="CANCELLED">Cancelled</option>
                </select>
                <select
                  value={filters.interviewType}
                  onChange={(e) => setFilters((p) => ({ ...p, interviewType: e.target.value }))}
                  className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
                >
                  <option value="">All Types</option>
                  <option value="ONLINE">Online</option>
                  <option value="ONSITE">Onsite</option>
                  <option value="PHONE">Phone</option>
                </select>
                <div className="flex gap-2 lg:col-span-2">
                  <button
                    type="submit"
                    disabled={filtering}
                    className="flex-1 rounded-lg bg-indigo-600 px-3 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                  >
                    {filtering ? 'Filtering...' : 'Filter'}
                  </button>
                  <button
                    type="button"
                    onClick={handleClearFilters}
                    className="rounded-lg border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                  >
                    Clear
                  </button>
                </div>
              </form>

              {interviews.length === 0 ? (
                <div className="mt-5 rounded-xl border border-dashed border-slate-200 bg-slate-50 px-6 py-12 text-center">
                  <Calendar className="mx-auto h-9 w-9 text-slate-300" />
                  <p className="mt-2 text-sm font-semibold text-slate-800">
                    No matching assigned interviews
                  </p>
                  <p className="mt-1 text-xs text-slate-500">
                    Try adjusting your search or filter criteria.
                  </p>
                </div>
              ) : (
                <div className="mt-5 grid gap-4 md:grid-cols-2">
                  {interviews.map((iv) => {
                    const evalInfo = getEvaluationBadgeInfo(iv, user?.id);
                    return (
                      <div
                        key={iv.id}
                        className="flex flex-col justify-between rounded-xl border border-slate-200 p-5 transition hover:border-indigo-200 hover:shadow-xs"
                      >
                        <div>
                          <div className="flex flex-wrap items-start justify-between gap-2">
                            <div>
                              <h3 className="font-bold text-slate-900">{iv.candidateName}</h3>
                              <p className="text-xs text-slate-600">
                                {iv.jobTitle} • {iv.companyName}
                              </p>
                            </div>
                            <span
                              className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getInterviewStatusBadge(
                                iv.status
                              )}`}
                            >
                              {formatEnumLabel(iv.status)}
                            </span>
                          </div>

                          <div className="mt-3 flex flex-wrap gap-2 text-[11px]">
                            <span className="rounded-md bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                              {iv.title}
                            </span>
                            <span className="rounded-md bg-violet-50 px-2 py-0.5 font-medium text-violet-700">
                              {formatEnumLabel(iv.roundType)} Round
                            </span>
                            <span className="inline-flex items-center gap-1 rounded-md bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                              <Video className="h-3 w-3 text-indigo-600" />
                              {formatEnumLabel(iv.interviewType)}
                            </span>
                            <span
                              className={`rounded-md border px-2 py-0.5 font-semibold ${evalInfo.classes}`}
                            >
                              {evalInfo.label}
                            </span>
                          </div>

                          <p className="mt-3 text-xs text-slate-500">{iv.scheduledDisplay}</p>
                          {iv.meetingLinkOrLocation && (
                            <p className="mt-1 flex items-center gap-1 text-xs text-indigo-700">
                              <MapPin className="h-3.5 w-3.5 shrink-0" />
                              <span className="truncate">{iv.meetingLinkOrLocation}</span>
                            </p>
                          )}
                        </div>

                        <div className="mt-4 flex flex-wrap items-center justify-end gap-2 border-t border-slate-100 pt-3">
                          <Link
                            to={`/interviewer/interviews/${iv.id}`}
                            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                          >
                            Interview Details
                          </Link>
                          {iv.status !== 'CANCELLED' && (
                            <Link
                              to={`/interviewer/interviews/${iv.id}/evaluate`}
                              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                            >
                              {evalInfo.status === 'SUBMITTED'
                                ? 'View Evaluation'
                                : evalInfo.status === 'DRAFT'
                                  ? 'Continue Draft'
                                  : 'Evaluate Candidate'}
                            </Link>
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </section>
          </>
        )}
      </main>

      <Footer />
    </div>
  );
}
