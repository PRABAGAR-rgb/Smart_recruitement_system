import {
  AlertCircle,
  Calendar,
  Clock,
  Eye,
  Loader2,
  MapPin,
  Search,
  Video,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatEnumLabel, getInterviewStatusBadge } from '../../utils/formatters';
import { getEvaluationBadgeInfo } from '../../utils/interviewerHelpers';

export default function InterviewerInterviewsPage() {
  const { user } = useAuth();
  const [interviews, setInterviews] = useState([]);
  const [filters, setFilters] = useState({
    q: '',
    status: '',
    interviewType: '',
    date: '',
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadInterviews = useCallback(async (activeFilters = {}) => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listAssignedInterviews(activeFilters);
      setInterviews(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load assigned interviews.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadInterviews();
  }, [loadInterviews]);

  const handleFilterSubmit = (e) => {
    e.preventDefault();
    loadInterviews(filters);
  };

  const handleReset = () => {
    const empty = { q: '', status: '', interviewType: '', date: '' };
    setFilters(empty);
    loadInterviews(empty);
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">My Interviews</h1>
            <p className="mt-1 text-sm text-slate-600">
              All candidate interviews assigned to you across rounds and formats.
            </p>
          </div>
          <Link
            to="/interviewer/dashboard"
            className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
          >
            &larr; Back to Dashboard
          </Link>
        </div>

        {error && (
          <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <form
          onSubmit={handleFilterSubmit}
          className="mt-6 grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-12"
        >
          <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 lg:col-span-4">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={filters.q}
              onChange={(e) => setFilters((p) => ({ ...p, q: e.target.value }))}
              placeholder="Search candidate, job title, company..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>
          <input
            type="date"
            value={filters.date}
            onChange={(e) => setFilters((p) => ({ ...p, date: e.target.value }))}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
          />
          <select
            value={filters.status}
            onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value }))}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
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
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm lg:col-span-2"
          >
            <option value="">All Modes</option>
            <option value="ONLINE">Online</option>
            <option value="ONSITE">Onsite</option>
            <option value="PHONE">Phone</option>
          </select>
          <div className="flex gap-2 lg:col-span-2">
            <button
              type="submit"
              className="flex-1 rounded-xl bg-indigo-600 px-3 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              Apply
            </button>
            <button
              type="button"
              onClick={handleReset}
              className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              Reset
            </button>
          </div>
        </form>

        <div className="mt-6 space-y-4">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading assigned interviews...
            </div>
          ) : interviews.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Calendar className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No assigned interviews</h2>
              <p className="mt-1 text-sm text-slate-600">
                Interviews assigned to you by a Recruiter or Company Admin will appear here.
              </p>
            </div>
          ) : (
            interviews.map((iv) => {
              const evalInfo = getEvaluationBadgeInfo(iv, user?.id);
              return (
                <div
                  key={iv.id}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
                >
                  <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-center">
                    <div>
                      <div className="flex flex-wrap items-center gap-2">
                        <h2 className="text-lg font-bold text-slate-900">{iv.candidateName}</h2>
                        <span
                          className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getInterviewStatusBadge(
                            iv.status
                          )}`}
                        >
                          {formatEnumLabel(iv.status)}
                        </span>
                        <span
                          className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${evalInfo.classes}`}
                        >
                          {evalInfo.label}
                        </span>
                      </div>
                      <p className="mt-1 text-sm font-medium text-slate-700">
                        {iv.title} ({formatEnumLabel(iv.roundType)} Round) • {iv.jobTitle} —{' '}
                        {iv.companyName}
                      </p>
                      <div className="mt-2 flex flex-wrap gap-4 text-xs text-slate-500">
                        <span className="inline-flex items-center gap-1">
                          <Calendar className="h-3.5 w-3.5 text-indigo-600" />
                          {iv.scheduledDisplay}
                        </span>
                        <span className="inline-flex items-center gap-1">
                          <Clock className="h-3.5 w-3.5 text-indigo-600" />
                          {iv.durationMinutes} mins
                        </span>
                        <span className="inline-flex items-center gap-1">
                          <Video className="h-3.5 w-3.5 text-indigo-600" />
                          {formatEnumLabel(iv.interviewType)}
                        </span>
                        {iv.meetingLinkOrLocation && (
                          <span className="inline-flex items-center gap-1 text-indigo-700">
                            <MapPin className="h-3.5 w-3.5 shrink-0" />
                            {iv.meetingLinkOrLocation}
                          </span>
                        )}
                      </div>
                    </div>

                    <div className="flex shrink-0 flex-wrap items-center gap-2">
                      <Link
                        to={`/interviewer/interviews/${iv.id}`}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <Eye className="h-3.5 w-3.5" />
                        View Details
                      </Link>
                      {iv.status !== 'CANCELLED' && (
                        <Link
                          to={`/interviewer/interviews/${iv.id}/evaluate`}
                          className="rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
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
                </div>
              );
            })
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
