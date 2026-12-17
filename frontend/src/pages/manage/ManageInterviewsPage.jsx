import {
  AlertCircle,
  Calendar,
  CheckCircle2,
  Clock,
  Loader2,
  MapPin,
  RefreshCw,
  Search,
  Users,
  X,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatDateTime,
  formatEnumLabel,
  formatTimeZoneOption,
  getDefaultTimeZones,
  getInterviewStatusBadge,
  normalizeTimeZone,
  getRecommendationBadge,
} from '../../utils/formatters';

export default function ManageInterviewsPage() {
  const [interviews, setInterviews] = useState([]);
  const [staffOptions, setStaffOptions] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleForm, setRescheduleForm] = useState({
    title: '',
    interviewType: 'ONLINE',
    scheduledAtLocal: '',
    timeZone: 'Asia/Kolkata',
    durationMinutes: 45,
    meetingLinkOrLocation: '',
    candidateInstructions: '',
    internalNotes: '',
    reason: '',
    interviewerUserIds: [],
  });
  const [savingReschedule, setSavingReschedule] = useState(false);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [cancelling, setCancelling] = useState(false);

  const timeZones = getDefaultTimeZones();

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [intRes, staffRes] = await Promise.all([
        recruitmentApi.listManagedInterviews(),
        recruitmentApi.listSelectableInterviewers(),
      ]);
      setInterviews(intRes?.data || []);
      setStaffOptions(staffRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load interviews.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const openRescheduleModal = (interview) => {
    setRescheduleTarget(interview);
    setRescheduleForm({
      title: interview.title || '',
      interviewType: interview.interviewType || 'ONLINE',
      scheduledAtLocal: interview.scheduledLocalIso || '',
      timeZone: normalizeTimeZone(interview.timeZone),
      durationMinutes: interview.durationMinutes || 45,
      meetingLinkOrLocation: interview.meetingLinkOrLocation || '',
      candidateInstructions: interview.candidateInstructions || '',
      internalNotes: interview.internalNotes || '',
      reason: '',
      interviewerUserIds: (interview.interviewers || []).map((i) => i.id),
    });
  };

  const toggleInterviewer = (id) => {
    setRescheduleForm((prev) => {
      const exists = prev.interviewerUserIds.includes(id);
      return {
        ...prev,
        interviewerUserIds: exists
          ? prev.interviewerUserIds.filter((item) => item !== id)
          : [...prev.interviewerUserIds, id],
      };
    });
  };

  const handleRescheduleSubmit = async (e) => {
    e.preventDefault();
    if (!rescheduleTarget) return;
    setError('');
    setNotice('');
    setSavingReschedule(true);
    try {
      await recruitmentApi.rescheduleInterview(rescheduleTarget.id, {
        ...rescheduleForm,
        durationMinutes: Number(rescheduleForm.durationMinutes),
      });
      setRescheduleTarget(null);
      setNotice('Interview rescheduled and participants notified.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to reschedule interview.').message);
    } finally {
      setSavingReschedule(false);
    }
  };

  const handleCancel = (interview) => {
    setCancelTarget(interview);
    setCancelReason('');
  };

  const handleConfirmCancel = async (e) => {
    e.preventDefault();
    if (!cancelTarget) return;
    setError('');
    setNotice('');
    setCancelling(true);
    try {
      await recruitmentApi.cancelInterview(cancelTarget.id, cancelReason.trim());
      setCancelTarget(null);
      setCancelReason('');
      setNotice('Interview cancelled and participants notified.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to cancel interview.').message);
    } finally {
      setCancelling(false);
    }
  };

  const handleComplete = async (interview) => {
    setError('');
    setNotice('');
    try {
      await recruitmentApi.completeInterview(interview.id);
      setNotice('Interview marked as completed.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to mark interview completed.').message);
    }
  };

  const filtered = interviews.filter((i) => {
    const matchesStatus = !statusFilter || i.status === statusFilter;
    const q = search.trim().toLowerCase();
    const matchesText =
      !q ||
      i.candidateName?.toLowerCase().includes(q) ||
      i.jobTitle?.toLowerCase().includes(q) ||
      i.title?.toLowerCase().includes(q);
    return matchesStatus && matchesText;
  });

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              Interview Schedule &amp; Feedback
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Manage upcoming rounds, reschedule or cancel slots, and review panel feedback. To
              schedule a new round, open any job&apos;s applicants.
            </p>
          </div>
          <Link
            to="/manage/jobs"
            className="inline-flex items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
          >
            Go to Manage Jobs
          </Link>
        </div>

        {(error || notice) && (
          <div className="mt-5">
            {error && (
              <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}
            {notice && (
              <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{notice}</span>
              </div>
            )}
          </div>
        )}

        <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:flex-row">
          <div className="flex flex-1 items-center gap-2 rounded-xl border border-slate-200 px-3 py-2">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by candidate, job title, or round..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm"
          >
            <option value="">All Statuses</option>
            <option value="SCHEDULED">SCHEDULED</option>
            <option value="IN_PROGRESS">IN_PROGRESS</option>
            <option value="RESCHEDULED">RESCHEDULED</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="CANCELLED">CANCELLED</option>
          </select>
        </div>

        <div className="mt-6 space-y-4">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading interviews...
            </div>
          ) : filtered.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Calendar className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No interviews found</h2>
              <p className="mt-1 text-sm text-slate-600">
                Open a job&apos;s applicant review screen to schedule an interview round.
              </p>
            </div>
          ) : (
            filtered.map((interview) => (
              <div
                key={interview.id}
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
              >
                <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                  <div>
                    <div className="flex flex-wrap items-center gap-2.5">
                      <h2 className="text-lg font-bold text-slate-900">{interview.title}</h2>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getInterviewStatusBadge(
                          interview.status
                        )}`}
                      >
                        {interview.status}
                      </span>
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700">
                        {formatEnumLabel(interview.interviewType)}
                      </span>
                      {interview.roundType && (
                        <span className="rounded-full bg-violet-50 px-2.5 py-0.5 text-xs font-medium text-violet-700">
                          {formatEnumLabel(interview.roundType)}
                        </span>
                      )}
                    </div>
                    <p className="mt-1 text-sm text-slate-700">
                      Candidate: <strong>{interview.candidateName}</strong> ({interview.candidateEmail})
                      {' • '}
                      <Link
                        to={`/manage/jobs/${interview.jobId}/applications`}
                        className="font-semibold text-indigo-600 hover:text-indigo-700"
                      >
                        {interview.jobTitle}
                      </Link>
                    </p>
                    <div className="mt-2 flex flex-wrap gap-4 text-xs text-slate-600">
                      <span className="inline-flex items-center gap-1">
                        <Clock className="h-3.5 w-3.5 text-indigo-600" />
                        {interview.scheduledDisplay} ({interview.durationMinutes} mins)
                      </span>
                      <span className="inline-flex items-center gap-1">
                        <Users className="h-3.5 w-3.5 text-indigo-600" />
                        Panel: {(interview.interviewers || []).map((i) => i.fullName).join(', ')}
                      </span>
                      {interview.meetingLinkOrLocation && (
                        <span className="inline-flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5 text-indigo-600" />
                          {interview.meetingLinkOrLocation}
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {interview.status !== 'CANCELLED' && interview.status !== 'COMPLETED' && (
                      <>
                        <button
                          type="button"
                          onClick={() => openRescheduleModal(interview)}
                          className="inline-flex items-center gap-1 rounded-xl border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <RefreshCw className="h-3.5 w-3.5" />
                          Reschedule
                        </button>
                        <button
                          type="button"
                          onClick={() => handleComplete(interview)}
                          className="inline-flex items-center gap-1 rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          Complete
                        </button>
                        <button
                          type="button"
                          onClick={() => handleCancel(interview)}
                          className="inline-flex items-center gap-1 rounded-xl border border-rose-200 px-3 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50"
                        >
                          <XCircle className="h-3.5 w-3.5" />
                          Cancel
                        </button>
                      </>
                    )}
                  </div>
                </div>

                {interview.feedbacks?.length > 0 && (
                  <div className="mt-4 border-t border-slate-100 pt-4">
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Submitted Feedback ({interview.feedbacks.length})
                    </p>
                    <div className="mt-2 grid gap-3 md:grid-cols-2">
                      {interview.feedbacks.map((fb) => (
                        <div
                          key={fb.id}
                          className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold text-slate-900">
                              {fb.interviewerName} ({fb.overallRating}/5)
                            </span>
                            {fb.recommendation && (
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getRecommendationBadge(
                                  fb.recommendation
                                )}`}
                              >
                                {formatEnumLabel(fb.recommendation)}
                              </span>
                            )}
                          </div>
                          {(fb.technicalRating ||
                            fb.communicationRating ||
                            fb.problemSolvingRating ||
                            fb.jobKnowledgeRating) && (
                            <p className="mt-1 text-[11px] text-slate-500">
                              {fb.technicalRating ? `Tech: ${fb.technicalRating}/5  ` : ''}
                              {fb.communicationRating ? `Comm: ${fb.communicationRating}/5  ` : ''}
                              {fb.problemSolvingRating ? `Problem Solving: ${fb.problemSolvingRating}/5  ` : ''}
                              {fb.jobKnowledgeRating ? `Job Knowledge: ${fb.jobKnowledgeRating}/5` : ''}
                            </p>
                          )}
                          <p className="mt-1.5 text-slate-700">{fb.summaryComments}</p>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {interview.history?.length > 0 && (
                  <div className="mt-4 border-t border-slate-100 pt-3 text-[11px] text-slate-500">
                    <span className="font-semibold text-slate-600">History: </span>
                    {interview.history
                      .map(
                        (h) =>
                          `${h.action} by ${h.changedByName} (${formatDateTime(h.changedAt)})`
                      )
                      .join(' • ')}
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      </main>

      {rescheduleTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-4">
              <h2 className="text-lg font-bold text-slate-900">Reschedule Interview</h2>
              <button
                type="button"
                onClick={() => setRescheduleTarget(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleRescheduleSubmit} className="mt-5 space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-xs font-medium text-slate-700">Round Title</label>
                  <input
                    type="text"
                    required
                    value={rescheduleForm.title}
                    onChange={(e) => setRescheduleForm((p) => ({ ...p, title: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Type</label>
                  <select
                    value={rescheduleForm.interviewType}
                    onChange={(e) =>
                      setRescheduleForm((p) => ({ ...p, interviewType: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    <option value="ONLINE">Online</option>
                    <option value="ONSITE">Onsite</option>
                    <option value="PHONE">Phone</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    New Date &amp; Time ({rescheduleForm.timeZone === 'Asia/Kolkata' ? 'IST' : rescheduleForm.timeZone}) *
                  </label>
                  <input
                    type="datetime-local"
                    required
                    value={rescheduleForm.scheduledAtLocal}
                    onChange={(e) =>
                      setRescheduleForm((p) => ({ ...p, scheduledAtLocal: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Time Zone *</label>
                  <select
                    value={rescheduleForm.timeZone}
                    onChange={(e) => setRescheduleForm((p) => ({ ...p, timeZone: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                  >
                    {timeZones.map((tz) => (
                      <option key={tz} value={tz}>
                        {formatTimeZoneOption(tz)}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Duration (minutes)
                  </label>
                  <input
                    type="number"
                    min="15"
                    max="480"
                    required
                    value={rescheduleForm.durationMinutes}
                    onChange={(e) =>
                      setRescheduleForm((p) => ({ ...p, durationMinutes: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Meeting Link / Location
                  </label>
                  <input
                    type="text"
                    value={rescheduleForm.meetingLinkOrLocation}
                    onChange={(e) =>
                      setRescheduleForm((p) => ({ ...p, meetingLinkOrLocation: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                  />
                </div>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700">
                  Assigned Interviewers
                </label>
                <div className="mt-1.5 flex flex-wrap gap-2">
                  {staffOptions.map((st) => {
                    const checked = rescheduleForm.interviewerUserIds.includes(st.id);
                    return (
                      <button
                        key={st.id}
                        type="button"
                        onClick={() => toggleInterviewer(st.id)}
                        className={`rounded-full border px-3 py-1 text-xs font-semibold ${
                          checked
                            ? 'border-indigo-500 bg-indigo-50 text-indigo-700'
                            : 'border-slate-300 bg-white text-slate-700'
                        }`}
                      >
                        {st.fullName} ({st.role})
                      </button>
                    );
                  })}
                </div>
              </div>

              <div>
                <label className="block text-xs font-medium text-slate-700">
                  Reschedule Reason (internal audit)
                </label>
                <input
                  type="text"
                  value={rescheduleForm.reason}
                  onChange={(e) => setRescheduleForm((p) => ({ ...p, reason: e.target.value }))}
                  placeholder="Optional reason for rescheduling"
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>

              <div className="flex justify-end gap-3 border-t border-slate-100 pt-4">
                <button
                  type="button"
                  onClick={() => setRescheduleTarget(null)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingReschedule}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {savingReschedule && <Loader2 className="h-4 w-4 animate-spin" />}
                  Save Reschedule
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {cancelTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="cancel-interview-modal-title"
        >
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl">
            <h2 id="cancel-interview-modal-title" className="text-lg font-bold text-slate-900">
              Cancel Interview
            </h2>
            <p className="mt-1 text-sm text-slate-600">
              Are you sure you want to cancel{' '}
              <span className="font-semibold text-slate-800">{cancelTarget.title}</span> for{' '}
              <span className="font-semibold text-slate-800">{cancelTarget.candidateName}</span>?
              Participants will be notified.
            </p>
            <form onSubmit={handleConfirmCancel} className="mt-4 space-y-4">
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Cancellation Reason (Optional)
                </label>
                <textarea
                  rows={3}
                  value={cancelReason}
                  onChange={(e) => setCancelReason(e.target.value)}
                  placeholder="Provide a brief reason for cancelling..."
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setCancelTarget(null)}
                  disabled={cancelling}
                  className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
                >
                  Keep Interview
                </button>
                <button
                  type="submit"
                  disabled={cancelling}
                  className="inline-flex items-center gap-2 rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700 disabled:opacity-60"
                >
                  {cancelling && <Loader2 className="h-4 w-4 animate-spin" />}
                  Confirm Cancel
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      <Footer />
    </div>
  );
}
