import {
  AlertCircle,
  ArrowRight,
  Bell,
  Bookmark,
  Briefcase,
  CalendarClock,
  CheckCircle2,
  ClipboardList,
  FileText,
  Loader2,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatCandidateStageLabel, formatDate, getStageBadge } from '../../utils/formatters';

function getSeverityBadge(severity) {
  switch (severity) {
    case 'HIGH':
      return 'border-rose-200 bg-rose-50 text-rose-800';
    case 'MEDIUM':
      return 'border-amber-200 bg-amber-50 text-amber-800';
    default:
      return 'border-indigo-200 bg-indigo-50 text-indigo-800';
  }
}

export default function CandidateDashboard() {
  const { user, profilePicture } = useAuth();
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getCandidateDashboard();
      setDashboard(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load candidate dashboard overview.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 space-y-8 px-4 py-10 sm:px-6 lg:px-8">
        {/* Hero */}
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 p-8 text-white shadow-md">
          <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-center">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center">
              <Link
                to="/candidate/profile"
                title="Manage profile photo"
                className="flex h-16 w-16 shrink-0 items-center justify-center overflow-hidden rounded-full border-2 border-indigo-400/50 bg-indigo-500/20 text-lg font-bold text-white shadow-sm transition hover:border-white"
              >
                {profilePicture ? (
                  <img
                    src={profilePicture}
                    alt={user?.fullName || 'Candidate'}
                    className="h-full w-full object-cover"
                  />
                ) : (
                  (user?.fullName || 'C').slice(0, 2).toUpperCase()
                )}
              </Link>
              <div>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-500/20 px-3 py-1 text-xs font-semibold text-indigo-200">
                  Candidate Workspace
                </span>
                <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">
                  Welcome back, {user?.fullName}
                </h1>
                <p className="mt-1 max-w-2xl text-sm text-slate-300">
                  Search published openings, apply cleanly with your PDF resume, and track every
                  application and interview in one place.
                </p>
              </div>
            </div>

            <div className="flex flex-wrap gap-3">
              <Link
                to="/jobs"
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-500"
              >
                <Briefcase className="h-4 w-4" />
                Browse Jobs
              </Link>
              <Link
                to="/candidate/profile#resume"
                className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
              >
                <FileText className="h-4 w-4" />
                Resume in Profile
              </Link>
              <Link
                to="/candidate/saved-jobs"
                className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
              >
                <Bookmark className="h-4 w-4" />
                Saved Jobs
              </Link>
            </div>
          </div>
        </div>

        {loading ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-14 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading your dashboard overview...
          </div>
        ) : error ? (
          <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
            <AlertCircle className="h-5 w-5 shrink-0" />
            <span>{error}</span>
          </div>
        ) : (
          <>
            {/* Live Overview Stats */}
            <section className="grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
              <Link
                to="/candidate/applications"
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-indigo-200 hover:shadow-md"
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    My Applications
                  </span>
                  <ClipboardList className="h-5 w-5 text-indigo-600" />
                </div>
                <p className="mt-3 text-3xl font-bold text-slate-900">
                  {dashboard?.totalApplications ?? 0}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {dashboard?.activeApplications ?? 0} active in hiring pipeline
                </p>
              </Link>

              <Link
                to="/candidate/interviews"
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-indigo-200 hover:shadow-md"
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Upcoming Interviews
                  </span>
                  <CalendarClock className="h-5 w-5 text-violet-600" />
                </div>
                <p className="mt-3 text-3xl font-bold text-slate-900">
                  {dashboard?.upcomingInterviewsCount ?? 0}
                </p>
                <p className="mt-1 text-xs text-slate-500">Scheduled &amp; confirmed rounds</p>
              </Link>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Pending Actions
                  </span>
                  <Bell className="h-5 w-5 text-amber-600" />
                </div>
                <p className="mt-3 text-3xl font-bold text-slate-900">
                  {dashboard?.pendingActions?.length ?? 0}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {dashboard?.unreadNotificationsCount ?? 0} unread notifications
                </p>
              </div>

              <Link
                to="/candidate/saved-jobs"
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-indigo-200 hover:shadow-md"
              >
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Saved Jobs &amp; Resumes
                  </span>
                  <Bookmark className="h-5 w-5 text-emerald-600" />
                </div>
                <p className="mt-3 text-3xl font-bold text-slate-900">
                  {dashboard?.savedJobsCount ?? 0}
                </p>
                <p className="mt-1 text-xs text-slate-500">
                  {dashboard?.resumesCount ?? 0} PDF resume
                  {(dashboard?.resumesCount ?? 0) === 1 ? '' : 's'} on file
                </p>
              </Link>
            </section>

            {/* Pending Actions + Recent Activity */}
            <section className="grid gap-6 lg:grid-cols-12">
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm lg:col-span-5">
                <h2 className="text-base font-bold text-slate-900">Pending Actions</h2>
                <p className="mt-1 text-xs text-slate-500">
                  Recommended steps to keep your applications ready.
                </p>

                {!dashboard?.pendingActions?.length ? (
                  <div className="mt-5 flex items-center gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
                    <CheckCircle2 className="h-5 w-5 shrink-0" />
                    <span>You&apos;re all caught up! No pending actions right now.</span>
                  </div>
                ) : (
                  <div className="mt-4 space-y-3">
                    {dashboard.pendingActions.map((item) => (
                      <div
                        key={item.key}
                        className={`rounded-xl border p-3.5 text-sm ${getSeverityBadge(
                          item.severity
                        )}`}
                      >
                        <p className="font-semibold">{item.title}</p>
                        <p className="mt-0.5 text-xs opacity-90">{item.description}</p>
                        <Link
                          to={item.targetPath}
                          className="mt-2 inline-flex items-center gap-1 text-xs font-semibold underline"
                        >
                          {item.actionLabel}
                          <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="space-y-6 lg:col-span-7">
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center justify-between">
                    <h2 className="text-base font-bold text-slate-900">Upcoming Interviews</h2>
                    <Link
                      to="/candidate/interviews"
                      className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                    >
                      View schedule &rarr;
                    </Link>
                  </div>
                  {!dashboard?.upcomingInterviews?.length ? (
                    <p className="mt-4 text-sm text-slate-500">
                      No upcoming interviews scheduled yet.
                    </p>
                  ) : (
                    <div className="mt-4 space-y-3">
                      {dashboard.upcomingInterviews.map((iv) => (
                        <div
                          key={iv.id}
                          className="flex flex-col justify-between gap-2 rounded-xl border border-slate-100 bg-slate-50 p-3.5 sm:flex-row sm:items-center"
                        >
                          <div>
                            <p className="text-sm font-semibold text-slate-900">
                              {iv.title} — {iv.jobTitle}
                            </p>
                            <p className="text-xs text-slate-600">
                              {iv.companyName} • {iv.scheduledDisplay}
                            </p>
                          </div>
                          <Link
                            to="/candidate/interviews"
                            className="text-xs font-semibold text-indigo-600 hover:underline"
                          >
                            Details
                          </Link>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center justify-between">
                    <h2 className="text-base font-bold text-slate-900">Recent Applications</h2>
                    <Link
                      to="/candidate/applications"
                      className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                    >
                      All applications &rarr;
                    </Link>
                  </div>
                  {!dashboard?.recentApplications?.length ? (
                    <p className="mt-4 text-sm text-slate-500">
                      You have not applied to any positions yet.
                    </p>
                  ) : (
                    <div className="mt-4 space-y-3">
                      {dashboard.recentApplications.map((app) => (
                        <div
                          key={app.id}
                          className="flex flex-col justify-between gap-2 rounded-xl border border-slate-100 bg-slate-50 p-3.5 sm:flex-row sm:items-center"
                        >
                          <div>
                            <Link
                              to={`/jobs/${app.jobId}`}
                              className="text-sm font-semibold text-slate-900 hover:text-indigo-600"
                            >
                              {app.jobTitle}
                            </Link>
                            <p className="text-xs text-slate-500">
                              {app.companyName} • Applied {formatDate(app.appliedAt)}
                            </p>
                          </div>
                          <span
                            className={`self-start rounded-full border px-2.5 py-0.5 text-xs font-semibold sm:self-center ${getStageBadge(
                              app.status
                            )}`}
                          >
                            {formatCandidateStageLabel(app.status)}
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </section>
          </>
        )}

      </main>

      <Footer />
    </div>
  );
}
