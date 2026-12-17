import {
  AlertCircle,
  ArrowLeft,
  Award,
  CalendarPlus,
  CheckCircle2,
  Clock,
  Download,
  ExternalLink,
  Info,
  Loader2,
  Lock,
  MessageSquarePlus,
  RefreshCw,
  Search,
  Send,
  Sparkles,
  Users,
  X,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatCompensation,
  formatDate,
  formatDateTime,
  formatEnumLabel,
  formatFileSize,
  formatTimeZoneOption,
  getDecisionBadge,
  getDefaultTimeZones,
  getInterviewStatusBadge,
  getOfferStatusBadge,
  getRecommendationBadge,
  getStageBadge,
} from '../../utils/formatters';

function getDefaultFutureDate(daysAhead) {
  const date = new Date(Date.now() + daysAhead * 24 * 60 * 60 * 1000);
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

function getDefaultScheduleDateTime() {
  const nextDay = new Date(Date.now() + 24 * 60 * 60 * 1000);
  nextDay.setHours(10, 0, 0, 0);
  const pad = (n) => String(n).padStart(2, '0');
  return `${nextDay.getFullYear()}-${pad(nextDay.getMonth() + 1)}-${pad(nextDay.getDate())}T${pad(
    nextDay.getHours(),
  )}:${pad(nextDay.getMinutes())}`;
}

function getMatchBadgeClasses(score) {
  const value = Number(score ?? 0);
  if (value >= 75) return 'bg-emerald-50 text-emerald-700 border-emerald-200';
  if (value >= 45) return 'bg-amber-50 text-amber-800 border-amber-200';
  return 'bg-slate-100 text-slate-700 border-slate-200';
}

export default function ManageApplicationsPage() {
  const { jobId } = useParams();
  const [job, setJob] = useState(null);
  const [stages, setStages] = useState([]);
  const [applications, setApplications] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [minMatch, setMinMatch] = useState('');
  const [sortBy, setSortBy] = useState('match_desc');
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState(null);

  const [targetStage, setTargetStage] = useState('');
  const [transitionNote, setTransitionNote] = useState('');
  const [newNote, setNewNote] = useState('');

  const [loading, setLoading] = useState(true);
  const [updatingStage, setUpdatingStage] = useState(false);
  const [addingNote, setAddingNote] = useState(false);
  const [recalculating, setRecalculating] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [appInterviews, setAppInterviews] = useState([]);
  const [loadingInterviews, setLoadingInterviews] = useState(false);
  const [staffOptions, setStaffOptions] = useState([]);
  const [showScheduleModal, setShowScheduleModal] = useState(false);
  const [savingSchedule, setSavingSchedule] = useState(false);
  const timeZones = getDefaultTimeZones();
  const [scheduleForm, setScheduleForm] = useState({
    title: 'Technical Interview',
    interviewType: 'ONLINE',
    roundType: 'TECHNICAL',
    scheduledAtLocal: getDefaultScheduleDateTime(),
    timeZone: 'Asia/Kolkata',
    durationMinutes: 45,
    meetingLinkOrLocation: '',
    candidateInstructions: '',
    internalNotes: '',
    interviewerUserIds: [],
  });
  const [scheduleError, setScheduleError] = useState('');

  const [decisions, setDecisions] = useState([]);
  const [appOffers, setAppOffers] = useState([]);
  const [decisionType, setDecisionType] = useState('KEEP_IN_STAGE');
  const [decisionReason, setDecisionReason] = useState('');
  const [savingDecision, setSavingDecision] = useState(false);
  const [showOfferModal, setShowOfferModal] = useState(false);
  const [savingOffer, setSavingOffer] = useState(false);
  const [offerForm, setOfferForm] = useState({
    jobTitle: '',
    compensationAmount: '',
    compensationCurrency: 'USD',
    compensationFrequency: 'ANNUAL',
    employmentType: 'FULL_TIME',
    workMode: 'ONSITE',
    startDate: getDefaultFutureDate(21),
    expirationDate: getDefaultFutureDate(7),
    terms: '',
    internalNotes: '',
    sendImmediately: false,
  });

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [jobRes, stagesRes, appsRes, staffRes] = await Promise.all([
        recruitmentApi.getManagedJob(jobId),
        recruitmentApi.getPipelineStages(),
        recruitmentApi.listJobApplications(jobId, {
          status: statusFilter,
          q: search.trim(),
          minMatch: minMatch ? Number(minMatch) : undefined,
          sortBy,
        }),
        recruitmentApi.listSelectableInterviewers(),
      ]);
      setJob(jobRes?.data || null);
      const stageList = stagesRes?.data || [];
      setStages(stageList);
      const list = appsRes?.data || [];
      setApplications(list);
      setStaffOptions(staffRes?.data || []);
      setSelectedId((prev) => {
        if (prev && list.some((a) => a.id === prev)) return prev;
        return list[0]?.id ?? null;
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to load job applications.').message);
    } finally {
      setLoading(false);
    }
  }, [jobId, statusFilter, search, minMatch, sortBy]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const selected = applications.find((a) => a.id === selectedId) || null;

  const loadApplicationInterviews = useCallback(async (applicationId) => {
    if (!applicationId) {
      setAppInterviews([]);
      return;
    }
    setLoadingInterviews(true);
    try {
      const res = await recruitmentApi.listApplicationInterviews(applicationId);
      setAppInterviews(res?.data || []);
    } catch {
      setAppInterviews([]);
    } finally {
      setLoadingInterviews(false);
    }
  }, []);

  const loadApplicationPhase6 = useCallback(async (applicationId) => {
    if (!applicationId) {
      setDecisions([]);
      setAppOffers([]);
      return;
    }
    try {
      const [decRes, offRes] = await Promise.all([
        recruitmentApi.listHiringDecisions(applicationId),
        recruitmentApi.listApplicationOffers(applicationId),
      ]);
      setDecisions(decRes?.data || []);
      setAppOffers(offRes?.data || []);
    } catch {
      setDecisions([]);
      setAppOffers([]);
    }
  }, []);

  useEffect(() => {
    if (selected) {
      const nextDefault = stages.find((s) => s !== selected.status) || '';
      setTargetStage(nextDefault);
      setTransitionNote('');
      setNewNote('');
      setDecisionType('KEEP_IN_STAGE');
      setDecisionReason('');
      loadApplicationInterviews(selected.id);
      loadApplicationPhase6(selected.id);
    } else {
      setAppInterviews([]);
      setDecisions([]);
      setAppOffers([]);
    }
  }, [selectedId, selected?.status, stages, loadApplicationInterviews, loadApplicationPhase6]);

  const handleRecordDecision = async (e) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    setNotice('');
    setSavingDecision(true);
    try {
      await recruitmentApi.recordHiringDecision(selected.id, {
        decisionType,
        internalReason: decisionReason.trim() || null,
      });
      setDecisionReason('');
      setNotice(`Hiring decision (${formatEnumLabel(decisionType)}) recorded.`);
      await Promise.all([loadData(), loadApplicationPhase6(selected.id)]);
    } catch (err) {
      setError(extractApiError(err, 'Unable to record hiring decision.').message);
    } finally {
      setSavingDecision(false);
    }
  };

  const openOfferModal = () => {
    if (!selected) return;
    setOfferForm({
      jobTitle: job?.title || '',
      compensationAmount: job?.maxSalary || job?.minSalary || '',
      compensationCurrency: 'USD',
      compensationFrequency: 'ANNUAL',
      employmentType: job?.employmentType || 'FULL_TIME',
      workMode: job?.workMode || 'ONSITE',
      startDate: getDefaultFutureDate(21),
      expirationDate: getDefaultFutureDate(7),
      terms: '',
      internalNotes: '',
      sendImmediately: false,
    });
    setShowOfferModal(true);
  };

  const handleCreateOffer = async (e) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    setNotice('');
    setSavingOffer(true);
    try {
      await recruitmentApi.createOffer({
        applicationId: selected.id,
        ...offerForm,
        compensationAmount: Number(offerForm.compensationAmount),
      });
      setShowOfferModal(false);
      setNotice(
        offerForm.sendImmediately
          ? 'Offer created and sent to candidate.'
          : 'Draft offer saved.',
      );
      await Promise.all([loadData(), loadApplicationPhase6(selected.id)]);
    } catch (err) {
      setError(extractApiError(err, 'Unable to create offer.').message);
    } finally {
      setSavingOffer(false);
    }
  };

  const handleSendDraftOffer = async (offerId) => {
    if (!selected) return;
    setError('');
    setNotice('');
    try {
      await recruitmentApi.sendOffer(offerId, 'Sent from application pipeline');
      setNotice('Offer sent to candidate and application moved to OFFER.');
      await Promise.all([loadData(), loadApplicationPhase6(selected.id)]);
    } catch (err) {
      setError(extractApiError(err, 'Unable to send offer.').message);
    }
  };

  const replaceApplication = (updated) => {
    setApplications((prev) => prev.map((a) => (a.id === updated.id ? updated : a)));
  };

  const handleStageChange = async (e) => {
    e.preventDefault();
    if (!selected || !targetStage) return;
    setError('');
    setNotice('');
    setUpdatingStage(true);
    try {
      const res = await recruitmentApi.updateApplicationStage(selected.id, {
        stage: targetStage,
        internalNote: transitionNote.trim() || null,
      });
      if (res?.data) replaceApplication(res.data);
      setTransitionNote('');
      setNotice(`Application moved to ${targetStage}.`);
    } catch (err) {
      setError(extractApiError(err, 'Unable to update application stage.').message);
    } finally {
      setUpdatingStage(false);
    }
  };

  const handleAddNote = async (e) => {
    e.preventDefault();
    if (!selected || !newNote.trim()) return;
    setError('');
    setNotice('');
    setAddingNote(true);
    try {
      const res = await recruitmentApi.addInternalNote(selected.id, newNote.trim());
      if (res?.data) replaceApplication(res.data);
      setNewNote('');
      setNotice('Internal recruiter note saved.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to save internal note.').message);
    } finally {
      setAddingNote(false);
    }
  };

  const handleRecalculateMatch = async () => {
    if (!selected) return;
    setError('');
    setNotice('');
    setRecalculating(true);
    try {
      const res = await recruitmentApi.recalculateMatch(selected.id);
      if (res?.data) replaceApplication(res.data);
      setNotice('Candidate match score refreshed from latest profile & resume.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to recalculate match score.').message);
    } finally {
      setRecalculating(false);
    }
  };

  const handleDownloadResume = async (resume) => {
    try {
      await recruitmentApi.downloadResume(resume.id, resume.fileName);
    } catch (err) {
      setError(extractApiError(err, 'Unable to download candidate resume.').message);
    }
  };

  const openScheduleModal = () => {
    if (!selected) return;
    setScheduleError('');
    setScheduleForm({
      title: `${job?.title ? `${job.title} — ` : ''}Technical Interview`,
      interviewType: 'ONLINE',
      roundType: 'TECHNICAL',
      scheduledAtLocal: getDefaultScheduleDateTime(),
      timeZone: 'Asia/Kolkata',
      durationMinutes: 45,
      meetingLinkOrLocation: '',
      candidateInstructions: '',
      internalNotes: '',
      interviewerUserIds: staffOptions[0]?.id ? [staffOptions[0].id] : [],
    });
    setShowScheduleModal(true);
  };

  const toggleInterviewer = (userId) => {
    setScheduleForm((prev) => {
      const exists = prev.interviewerUserIds.includes(userId);
      return {
        ...prev,
        interviewerUserIds: exists
          ? prev.interviewerUserIds.filter((id) => id !== userId)
          : [...prev.interviewerUserIds, userId],
      };
    });
  };

  const handleScheduleInterview = async (e) => {
    e.preventDefault();
    if (!selected || savingSchedule) return;
    setScheduleError('');
    setError('');
    setNotice('');

    if (!scheduleForm.title || scheduleForm.title.trim().length < 3) {
      setScheduleError('Interview title is required (at least 3 characters).');
      return;
    }
    if (!scheduleForm.interviewType || !scheduleForm.roundType) {
      setScheduleError('Interview format and round are required.');
      return;
    }
    const duration = Number(scheduleForm.durationMinutes);
    if (Number.isNaN(duration) || duration < 15 || duration > 480) {
      setScheduleError('Duration must be between 15 and 480 minutes.');
      return;
    }
    if (!scheduleForm.scheduledAtLocal) {
      setScheduleError('Date & Time (IST) is required.');
      return;
    }
    if (
      (scheduleForm.interviewType === 'ONLINE' || scheduleForm.interviewType === 'ONSITE') &&
      !scheduleForm.meetingLinkOrLocation.trim()
    ) {
      setScheduleError(
        scheduleForm.interviewType === 'ONLINE'
          ? 'Meeting link is required for online interviews.'
          : 'Onsite address or room location is required for onsite interviews.'
      );
      return;
    }
    if (scheduleForm.interviewerUserIds.length === 0) {
      setScheduleError('Assign at least one interviewer.');
      return;
    }

    setSavingSchedule(true);
    try {
      await recruitmentApi.scheduleInterview({
        applicationId: selected.id,
        ...scheduleForm,
        durationMinutes: duration,
      });
      setShowScheduleModal(false);
      setNotice('Interview scheduled in IST and candidate & interviewers notified.');
      await Promise.all([loadData(), loadApplicationInterviews(selected.id)]);
    } catch (err) {
      setScheduleError(extractApiError(err, 'Unable to schedule interview.').message);
    } finally {
      setSavingSchedule(false);
    }
  };

  const handleCompleteInterview = async (interviewId) => {
    setError('');
    setNotice('');
    try {
      await recruitmentApi.completeInterview(interviewId);
      setNotice('Interview marked as completed.');
      if (selected) await loadApplicationInterviews(selected.id);
    } catch (err) {
      setError(extractApiError(err, 'Unable to mark interview completed.').message);
    }
  };

  const handleCancelInterview = async (interviewId) => {
    const reason = window.prompt('Optional cancellation reason:', '');
    if (reason === null) return;
    setError('');
    setNotice('');
    try {
      await recruitmentApi.cancelInterview(interviewId, reason);
      setNotice('Interview cancelled and participants notified.');
      if (selected) await loadApplicationInterviews(selected.id);
    } catch (err) {
      setError(extractApiError(err, 'Unable to cancel interview.').message);
    }
  };

  const matchScore = Number(selected?.matchInsight?.matchPercentage ?? 0);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <Link
          to="/manage/jobs"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 transition hover:text-indigo-600"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to Manage Jobs
        </Link>

        <div className="mt-4 flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              {job ? `${job.title} — Screening & Pipeline` : 'Application Pipeline Review'}
            </h1>
            {job && (
              <p className="mt-1 text-sm text-slate-600">
                {job.company?.name} • {job.location} • Status: <strong>{job.status}</strong>
              </p>
            )}
          </div>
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

        <div className="mt-6 grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:grid-cols-2 lg:grid-cols-12">
          <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 lg:col-span-5">
            <Search className="h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search applicants by name or email..."
              className="w-full bg-transparent text-sm focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none lg:col-span-3"
          >
            <option value="">All Pipeline Stages</option>
            {stages.map((stage) => (
              <option key={stage} value={stage}>
                {stage}
              </option>
            ))}
          </select>
          <select
            value={minMatch}
            onChange={(e) => setMinMatch(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none lg:col-span-2"
          >
            <option value="">Any Match %</option>
            <option value="25">25%+ Match</option>
            <option value="50">50%+ Match</option>
            <option value="75">75%+ Match</option>
          </select>
          <select
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none lg:col-span-2"
          >
            <option value="match_desc">Highest Match</option>
            <option value="match_asc">Lowest Match</option>
            <option value="applied_desc">Newest Applied</option>
            <option value="applied_asc">Oldest Applied</option>
            <option value="experience_desc">Most Experience</option>
          </select>
        </div>

        {loading ? (
          <div className="mt-6 flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading applications...
          </div>
        ) : applications.length === 0 ? (
          <div className="mt-6 rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
            <Users className="mx-auto h-10 w-10 text-slate-300" />
            <h2 className="mt-3 text-lg font-semibold text-slate-900">No applications found</h2>
            <p className="mt-1 text-sm text-slate-600">
              Try adjusting your stage/match filters or wait for candidates to apply.
            </p>
          </div>
        ) : (
          <div className="mt-6 grid gap-6 lg:grid-cols-12">
            {/* Applicant List */}
            <div className="space-y-3 lg:col-span-5">
              {applications.map((app) => {
                const isSelected = selected?.id === app.id;
                const score = Number(app.matchInsight?.matchPercentage ?? 0);
                return (
                  <button
                    key={app.id}
                    type="button"
                    onClick={() => setSelectedId(app.id)}
                    className={`w-full rounded-2xl border p-4 text-left transition ${
                      isSelected
                        ? 'border-indigo-500 bg-indigo-50/40 shadow-sm'
                        : 'border-slate-200 bg-white hover:border-slate-300'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-semibold text-slate-900">{app.candidate.fullName}</p>
                        <p className="text-xs text-slate-500">{app.candidate.email}</p>
                      </div>
                      <div className="flex flex-col items-end gap-1">
                        <span
                          className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getStageBadge(
                            app.status
                          )}`}
                        >
                          {app.status}
                        </span>
                        <span
                          className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getMatchBadgeClasses(
                            score
                          )}`}
                        >
                          {score.toFixed(0)}% match
                        </span>
                      </div>
                    </div>
                    {app.candidate.headline && (
                      <p className="mt-2 line-clamp-1 text-xs text-slate-600">
                        {app.candidate.headline}
                      </p>
                    )}
                    <p className="mt-2 text-xs text-slate-400">
                      {app.candidate.yearsOfExperience ?? 0} yrs exp • Applied{' '}
                      {formatDateTime(app.appliedAt)}
                    </p>
                  </button>
                );
              })}
            </div>

            {/* Selected Application Detail + Match Insights + Pipeline Controls */}
            {selected && (
              <div className="space-y-6 lg:col-span-7">
                {/* Decision-Support Match Insight Card */}
                {selected.matchInsight && (
                  <div className="rounded-2xl border border-indigo-200 bg-white p-6 shadow-sm">
                    <div className="flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center gap-2">
                        <div className="rounded-xl bg-indigo-50 p-2 text-indigo-600">
                          <Sparkles className="h-5 w-5" />
                        </div>
                        <div>
                          <h2 className="text-base font-bold text-slate-900">
                            Qualification Match Insight
                          </h2>
                          <p className="text-xs text-slate-500">
                            Skills, experience &amp; qualifications comparison
                          </p>
                        </div>
                      </div>
                      <div className="flex items-center gap-2">
                        <span
                          className={`rounded-full border px-3 py-1 text-sm font-bold ${getMatchBadgeClasses(
                            matchScore
                          )}`}
                        >
                          {matchScore.toFixed(0)}% Match
                        </span>
                        <button
                          type="button"
                          disabled={recalculating}
                          onClick={handleRecalculateMatch}
                          title="Recalculate from latest profile and resume"
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-2.5 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                        >
                          <RefreshCw
                            className={`h-3.5 w-3.5 ${recalculating ? 'animate-spin' : ''}`}
                          />
                          Refresh
                        </button>
                      </div>
                    </div>

                    <div className="mt-4 h-2.5 w-full overflow-hidden rounded-full bg-slate-100">
                      <div
                        className="h-full rounded-full bg-indigo-600 transition-all"
                        style={{ width: `${Math.min(100, Math.max(0, matchScore))}%` }}
                      />
                    </div>

                    {selected.matchInsight.explanation && (
                      <p className="mt-3 text-xs leading-relaxed text-slate-600">
                        {selected.matchInsight.explanation}
                      </p>
                    )}

                    <div className="mt-4 grid gap-4 sm:grid-cols-2">
                      <div>
                        <p className="text-xs font-semibold uppercase tracking-wide text-emerald-700">
                          Matched Skills
                        </p>
                        <div className="mt-1.5 flex flex-wrap gap-1.5">
                          {selected.matchInsight.matchedSkills?.length > 0 ? (
                            selected.matchInsight.matchedSkills.map((sk) => (
                              <span
                                key={sk}
                                className="rounded-lg bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700"
                              >
                                {sk}
                              </span>
                            ))
                          ) : (
                            <span className="text-xs text-slate-400">None matched</span>
                          )}
                        </div>
                      </div>
                      <div>
                        <p className="text-xs font-semibold uppercase tracking-wide text-amber-800">
                          Missing Required Skills
                        </p>
                        <div className="mt-1.5 flex flex-wrap gap-1.5">
                          {selected.matchInsight.missingSkills?.length > 0 ? (
                            selected.matchInsight.missingSkills.map((sk) => (
                              <span
                                key={sk}
                                className="rounded-lg bg-amber-50 px-2.5 py-0.5 text-xs font-medium text-amber-800"
                              >
                                {sk}
                              </span>
                            ))
                          ) : (
                            <span className="text-xs text-slate-400">No missing required skills</span>
                          )}
                        </div>
                      </div>
                    </div>

                    <div className="mt-4 flex items-start gap-2 rounded-xl bg-slate-50 px-3 py-2 text-[11px] text-slate-500">
                      <Info className="mt-0.5 h-3.5 w-3.5 shrink-0 text-slate-400" />
                      <span>{selected.matchInsight.advisoryNote}</span>
                    </div>
                  </div>
                )}

                {/* Candidate Overview & Resume Screening Details */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div>
                      <h2 className="text-xl font-bold text-slate-900">
                        {selected.candidate.fullName}
                      </h2>
                      <p className="text-sm text-slate-600">{selected.candidate.email}</p>
                      {selected.candidate.headline && (
                        <p className="mt-1 text-sm font-medium text-slate-700">
                          {selected.candidate.headline}
                        </p>
                      )}
                    </div>
                    <span
                      className={`rounded-full border px-3 py-1 text-xs font-semibold ${getStageBadge(
                        selected.status
                      )}`}
                    >
                      {selected.status}
                    </span>
                  </div>

                  <div className="mt-4 flex flex-wrap gap-3 text-xs text-slate-600">
                    {selected.candidate.location && (
                      <span className="rounded-lg bg-slate-100 px-2.5 py-1">
                        {selected.candidate.location}
                      </span>
                    )}
                    <span className="rounded-lg bg-slate-100 px-2.5 py-1">
                      {selected.candidate.yearsOfExperience ?? 0} yrs experience
                    </span>
                    {selected.candidate.phone && (
                      <span className="rounded-lg bg-slate-100 px-2.5 py-1">
                        {selected.candidate.phone}
                      </span>
                    )}
                    {selected.candidate.linkedinUrl && (
                      <a
                        href={selected.candidate.linkedinUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex items-center gap-1 rounded-lg bg-indigo-50 px-2.5 py-1 font-medium text-indigo-700"
                      >
                        LinkedIn <ExternalLink className="h-3 w-3" />
                      </a>
                    )}
                    {selected.candidate.portfolioUrl && (
                      <a
                        href={selected.candidate.portfolioUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="inline-flex items-center gap-1 rounded-lg bg-indigo-50 px-2.5 py-1 font-medium text-indigo-700"
                      >
                        Portfolio <ExternalLink className="h-3 w-3" />
                      </a>
                    )}
                  </div>

                  {(selected.candidate.skills?.length > 0 ||
                    selected.candidate.education ||
                    selected.candidate.certifications) && (
                    <div className="mt-4 space-y-2 border-t border-slate-100 pt-4 text-xs text-slate-600">
                      {selected.candidate.skills?.length > 0 && (
                        <div>
                          <span className="font-semibold text-slate-700">Profile Skills: </span>
                          {selected.candidate.skills.join(', ')}
                        </div>
                      )}
                      {selected.candidate.education && (
                        <div>
                          <span className="font-semibold text-slate-700">Education: </span>
                          {selected.candidate.education}
                        </div>
                      )}
                      {selected.candidate.certifications && (
                        <div>
                          <span className="font-semibold text-slate-700">Certifications: </span>
                          {selected.candidate.certifications}
                        </div>
                      )}
                    </div>
                  )}

                  {selected.resume && (
                    <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div className="text-xs">
                          <p className="font-semibold text-slate-800">{selected.resume.fileName}</p>
                          <p className="text-slate-500">
                            {formatFileSize(selected.resume.fileSize)} • Parse Status:{' '}
                            <strong>{selected.resume.parseStatus || 'PENDING'}</strong>
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => handleDownloadResume(selected.resume)}
                          className="inline-flex items-center gap-1.5 rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-indigo-600 shadow-sm ring-1 ring-slate-200 hover:bg-indigo-50"
                        >
                          <Download className="h-3.5 w-3.5" />
                          Download PDF
                        </button>
                      </div>
                      {selected.resume.parseMessage && (
                        <p className="mt-2 text-xs text-slate-600">
                          {selected.resume.parseMessage}
                        </p>
                      )}
                      {(selected.resume.parsedEducation ||
                        selected.resume.parsedCertifications ||
                        selected.resume.detectedExperienceYears != null) && (
                        <div className="mt-2 grid gap-1.5 border-t border-slate-200/70 pt-2 text-xs text-slate-600 sm:grid-cols-2">
                          {selected.resume.detectedExperienceYears != null && (
                            <p>
                              <strong>Detected Exp:</strong>{' '}
                              {selected.resume.detectedExperienceYears} yrs
                            </p>
                          )}
                          {selected.resume.parsedEducation && (
                            <p>
                              <strong>Extracted Education:</strong>{' '}
                              {selected.resume.parsedEducation}
                            </p>
                          )}
                          {selected.resume.parsedCertifications && (
                            <p className="sm:col-span-2">
                              <strong>Extracted Certifications:</strong>{' '}
                              {selected.resume.parsedCertifications}
                            </p>
                          )}
                        </div>
                      )}
                    </div>
                  )}

                  {selected.coverLetter && (
                    <div className="mt-4 rounded-xl bg-slate-50 p-4 text-sm text-slate-700">
                      <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                        Cover Letter
                      </p>
                      <p className="mt-1 whitespace-pre-line">{selected.coverLetter}</p>
                    </div>
                  )}
                </div>

                {/* Interviews & Private Feedback */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <h3 className="text-base font-semibold text-slate-900">
                        Interviews &amp; Panel Feedback
                      </h3>
                      <p className="text-xs text-slate-500">
                        Schedule rounds, assign interviewers, and review private scorecards before
                        moving stages.
                      </p>
                    </div>
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        to="/manage/interviews"
                        className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        All Interviews
                      </Link>
                      <button
                        type="button"
                        onClick={openScheduleModal}
                        disabled={selected.status === 'REJECTED' || selected.status === 'HIRED'}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-50"
                      >
                        <CalendarPlus className="h-3.5 w-3.5" />
                        Schedule Interview
                      </button>
                    </div>
                  </div>

                  {loadingInterviews ? (
                    <div className="mt-4 flex items-center gap-2 text-xs text-slate-500">
                      <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
                      Loading interviews...
                    </div>
                  ) : appInterviews.length === 0 ? (
                    <p className="mt-4 rounded-xl border border-dashed border-slate-200 bg-slate-50 p-4 text-xs text-slate-500">
                      No interviews scheduled yet for this application.
                    </p>
                  ) : (
                    <div className="mt-4 space-y-4">
                      {appInterviews.map((iv) => (
                        <div
                          key={iv.id}
                          className="rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                        >
                          <div className="flex flex-wrap items-start justify-between gap-2">
                            <div>
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="text-sm font-semibold text-slate-900">
                                  {iv.title}
                                </span>
                                <span
                                  className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getInterviewStatusBadge(
                                    iv.status,
                                  )}`}
                                >
                                  {formatEnumLabel(iv.status)}
                                </span>
                                <span className="rounded-full bg-slate-200/80 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                                  {formatEnumLabel(iv.interviewType)}
                                </span>
                                {iv.roundType && (
                                  <span className="rounded-full bg-violet-100 px-2 py-0.5 text-[11px] font-medium text-violet-700">
                                    {formatEnumLabel(iv.roundType)}
                                  </span>
                                )}
                              </div>
                              <p className="mt-1 text-xs text-slate-600">
                                {iv.scheduledDisplay || iv.formattedLocalTime} ({iv.durationMinutes} min)
                              </p>
                              {iv.meetingLinkOrLocation && (
                                <p className="mt-1 text-xs text-indigo-700">
                                  Location / Link: {iv.meetingLinkOrLocation}
                                </p>
                              )}
                              {iv.interviewers?.length > 0 && (
                                <p className="mt-1 text-xs text-slate-600">
                                  Panel: {iv.interviewers.map((p) => p.fullName).join(', ')}
                                </p>
                              )}
                            </div>

                            {iv.status === 'SCHEDULED' || iv.status === 'RESCHEDULED' || iv.status === 'IN_PROGRESS' ? (
                              <div className="flex items-center gap-1.5">
                                <button
                                  type="button"
                                  onClick={() => handleCompleteInterview(iv.id)}
                                  className="inline-flex items-center gap-1 rounded-lg border border-emerald-200 bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                                >
                                  <CheckCircle2 className="h-3.5 w-3.5" />
                                  Complete
                                </button>
                                <button
                                  type="button"
                                  onClick={() => handleCancelInterview(iv.id)}
                                  className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                                >
                                  <XCircle className="h-3.5 w-3.5" />
                                  Cancel
                                </button>
                              </div>
                            ) : null}
                          </div>

                          {iv.internalNotes && (
                            <p className="mt-2 rounded-lg bg-amber-50/70 px-3 py-2 text-xs text-amber-900">
                              <strong>Internal scheduling note:</strong> {iv.internalNotes}
                            </p>
                          )}

                          {/* Private Interview Feedback Scorecards */}
                          <div className="mt-3 border-t border-slate-200 pt-3">
                            <div className="flex items-center justify-between">
                              <span className="text-xs font-semibold text-slate-700">
                                Interviewer Feedback ({(iv.feedbacks || iv.feedback || []).length})
                              </span>
                              <span className="inline-flex items-center gap-1 text-[11px] font-medium text-amber-800">
                                <Lock className="h-3 w-3" />
                                Staff only
                              </span>
                            </div>
                            {!(iv.feedbacks || iv.feedback) || (iv.feedbacks || iv.feedback).length === 0 ? (
                              <p className="mt-1.5 text-xs text-slate-500">
                                No feedback submitted yet.
                              </p>
                            ) : (
                              <div className="mt-2 space-y-2">
                                {(iv.feedbacks || iv.feedback).map((fb) => (
                                  <div
                                    key={fb.id}
                                    className="rounded-lg border border-slate-200 bg-white p-3 text-xs"
                                  >
                                    <div className="flex flex-wrap items-center justify-between gap-2">
                                      <span className="font-semibold text-slate-800">
                                        {fb.interviewerName}
                                      </span>
                                      <div className="flex items-center gap-2">
                                        <span className="font-semibold text-slate-700">
                                          Rating: {fb.overallRating}/5
                                        </span>
                                        {fb.recommendation && (
                                          <span
                                            className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getRecommendationBadge(
                                              fb.recommendation,
                                            )}`}
                                          >
                                            {formatEnumLabel(fb.recommendation)}
                                          </span>
                                        )}
                                      </div>
                                    </div>
                                    {(fb.technicalRating ||
                                      fb.communicationRating ||
                                      fb.problemSolvingRating ||
                                      fb.jobKnowledgeRating) && (
                                      <p className="mt-1 text-slate-500">
                                        {fb.technicalRating ? `Tech: ${fb.technicalRating}/5  ` : ''}
                                        {fb.communicationRating
                                          ? `Comm: ${fb.communicationRating}/5  `
                                          : ''}
                                        {fb.problemSolvingRating
                                          ? `Problem Solving: ${fb.problemSolvingRating}/5  `
                                          : ''}
                                        {fb.jobKnowledgeRating
                                          ? `Job Knowledge: ${fb.jobKnowledgeRating}/5`
                                          : ''}
                                      </p>
                                    )}
                                    {fb.strengths && (
                                      <p className="mt-1 text-slate-700">
                                        <strong>Strengths:</strong> {fb.strengths}
                                      </p>
                                    )}
                                    {fb.concerns && (
                                      <p className="mt-1 text-slate-700">
                                        <strong>Concerns:</strong> {fb.concerns}
                                      </p>
                                    )}
                                    {fb.summaryComments && (
                                      <p className="mt-1 text-slate-700">{fb.summaryComments}</p>
                                    )}
                                    <p className="mt-1 text-[11px] text-slate-400">
                                      Updated {formatDateTime(fb.updatedAt)}
                                    </p>
                                  </div>
                                ))}
                              </div>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                {/* Hiring Decisions & Offers */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <div>
                      <h3 className="text-base font-semibold text-slate-900">
                        Final Hiring Decision &amp; Offer
                      </h3>
                      <p className="text-xs text-slate-500">
                        Record hire/reject/hold decisions privately or create and send an official
                        offer (available in SCREENING, INTERVIEW, or OFFER stage).
                      </p>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      <Link
                        to="/manage/offers"
                        className="rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        All Offers
                      </Link>
                      <button
                        type="button"
                        onClick={openOfferModal}
                        disabled={
                          !['SCREENING', 'INTERVIEW', 'OFFER'].includes(selected.status) ||
                          appOffers.some((o) =>
                            ['DRAFT', 'SENT', 'ACCEPTED'].includes(o.status),
                          )
                        }
                        className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 disabled:cursor-not-allowed disabled:opacity-50"
                      >
                        <Award className="h-3.5 w-3.5" />
                        Create Offer
                      </button>
                    </div>
                  </div>

                  {/* Record Decision Form */}
                  <form
                    onSubmit={handleRecordDecision}
                    className="mt-4 rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                  >
                    <div className="grid gap-3 sm:grid-cols-3">
                      <div>
                        <label className="block text-xs font-medium text-slate-700">
                          Decision
                        </label>
                        <select
                          value={decisionType}
                          onChange={(e) => setDecisionType(e.target.value)}
                          disabled={['HIRED', 'REJECTED'].includes(selected.status)}
                          className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm disabled:opacity-60"
                        >
                          <option value="KEEP_IN_STAGE">Keep in Current Stage</option>
                          <option value="HIRE">Hire (from INTERVIEW / OFFER)</option>
                          <option value="REJECT">Reject Candidate</option>
                        </select>
                      </div>
                      <div className="sm:col-span-2">
                        <label className="flex items-center gap-1 text-xs font-medium text-slate-700">
                          <Lock className="h-3 w-3 text-amber-600" />
                          Private Internal Reason (hidden from candidate)
                        </label>
                        <input
                          type="text"
                          value={decisionReason}
                          onChange={(e) => setDecisionReason(e.target.value)}
                          disabled={['HIRED', 'REJECTED'].includes(selected.status)}
                          placeholder="Internal rationale recorded in decision & audit history..."
                          className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm disabled:opacity-60"
                        />
                      </div>
                    </div>
                    <div className="mt-3 flex items-center justify-between gap-2">
                      <span className="text-[11px] text-slate-500">
                        {['HIRED', 'REJECTED'].includes(selected.status)
                          ? `Application already finalized as ${selected.status}.`
                          : 'HIRE requires INTERVIEW or OFFER stage with no pending open offer.'}
                      </span>
                      <button
                        type="submit"
                        disabled={
                          savingDecision || ['HIRED', 'REJECTED'].includes(selected.status)
                        }
                        className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
                      >
                        {savingDecision && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                        Record Decision
                      </button>
                    </div>
                  </form>

                  {/* Decision Audit Log */}
                  {decisions.length > 0 && (
                    <div className="mt-4 space-y-2">
                      <p className="text-xs font-semibold text-slate-700">Decision History</p>
                      {decisions.map((dec) => (
                        <div
                          key={dec.id}
                          className="rounded-xl border border-slate-200 bg-white p-3 text-xs"
                        >
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <div className="flex items-center gap-2">
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getDecisionBadge(
                                  dec.decisionType,
                                )}`}
                              >
                                {formatEnumLabel(dec.decisionType)}
                              </span>
                              <span className="text-slate-600">
                                {dec.previousStage} → {dec.resultingStage}
                              </span>
                            </div>
                            <span className="text-slate-400">
                              {dec.decidedByName} • {formatDateTime(dec.decidedAt)}
                            </span>
                          </div>
                          {dec.internalReason && (
                            <p className="mt-1.5 text-slate-700">
                              <strong>Internal reason:</strong> {dec.internalReason}
                            </p>
                          )}
                        </div>
                      ))}
                    </div>
                  )}

                  {/* Application Offers */}
                  {appOffers.length > 0 && (
                    <div className="mt-4 space-y-2.5 border-t border-slate-100 pt-4">
                      <p className="text-xs font-semibold text-slate-700">Offers</p>
                      {appOffers.map((offer) => (
                        <div
                          key={offer.id}
                          className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-3.5 text-xs"
                        >
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-semibold text-slate-900">{offer.jobTitle}</span>
                              <span
                                className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getOfferStatusBadge(
                                  offer.status,
                                )}`}
                              >
                                {formatEnumLabel(offer.status)}
                              </span>
                            </div>
                            <p className="mt-1 text-slate-600">
                              {formatCompensation(
                                offer.compensationAmount,
                                offer.compensationCurrency,
                                offer.compensationFrequency,
                              )}{' '}
                              • Start {formatDate(offer.startDate)} • Expires{' '}
                              {formatDate(offer.expirationDate)}
                            </p>
                          </div>
                          <div className="flex items-center gap-2">
                            {offer.status === 'DRAFT' && (
                              <button
                                type="button"
                                onClick={() => handleSendDraftOffer(offer.id)}
                                className="inline-flex items-center gap-1 rounded-lg bg-indigo-600 px-3 py-1.5 font-semibold text-white hover:bg-indigo-700"
                              >
                                <Send className="h-3.5 w-3.5" />
                                Send Offer
                              </button>
                            )}
                            {offer.status === 'ACCEPTED' && (
                              <Link
                                to="/manage/onboarding"
                                className="font-semibold text-emerald-700 hover:underline"
                              >
                                Open Onboarding →
                              </Link>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                {/* Move Pipeline Stage */}
                <form
                  onSubmit={handleStageChange}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
                >
                  <h3 className="text-base font-semibold text-slate-900">Move Pipeline Stage</h3>
                  <div className="mt-4 grid gap-4 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Target Stage
                      </label>
                      <select
                        value={targetStage}
                        onChange={(e) => setTargetStage(e.target.value)}
                        className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        {stages
                          .filter((s) => s !== selected.status)
                          .map((stage) => (
                            <option key={stage} value={stage}>
                              {stage}
                            </option>
                          ))}
                      </select>
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Internal Transition Note (optional)
                      </label>
                      <input
                        type="text"
                        value={transitionNote}
                        onChange={(e) => setTransitionNote(e.target.value)}
                        placeholder="Private note hidden from candidate"
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                      />
                    </div>
                  </div>
                  <div className="mt-4 flex justify-end">
                    <button
                      type="submit"
                      disabled={updatingStage || !targetStage}
                      className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                    >
                      {updatingStage && <Loader2 className="h-4 w-4 animate-spin" />}
                      Update Stage
                    </button>
                  </div>
                </form>

                {/* Private Internal Notes */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center justify-between">
                    <h3 className="text-base font-semibold text-slate-900">
                      Private Internal Notes
                    </h3>
                    <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800">
                      <Lock className="h-3 w-3" />
                      Hidden from Candidate
                    </span>
                  </div>

                  <form onSubmit={handleAddNote} className="mt-4 flex gap-2">
                    <input
                      type="text"
                      value={newNote}
                      onChange={(e) => setNewNote(e.target.value)}
                      placeholder="Record an internal evaluation note..."
                      className="flex-1 rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                    />
                    <button
                      type="submit"
                      disabled={addingNote || !newNote.trim()}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
                    >
                      {addingNote ? (
                        <Loader2 className="h-4 w-4 animate-spin" />
                      ) : (
                        <MessageSquarePlus className="h-4 w-4" />
                      )}
                      Add Note
                    </button>
                  </form>

                  <div className="mt-4 space-y-2.5">
                    {selected.internalNotes?.length === 0 ? (
                      <p className="text-xs text-slate-500">No internal notes recorded yet.</p>
                    ) : (
                      selected.internalNotes.map((note) => (
                        <div
                          key={note.id}
                          className="rounded-xl border border-amber-100 bg-amber-50/40 p-3 text-sm"
                        >
                          <p className="text-slate-800">{note.content}</p>
                          <p className="mt-1 text-xs text-slate-500">
                            {note.authorName} • {formatDateTime(note.createdAt)}
                          </p>
                        </div>
                      ))
                    )}
                  </div>
                </div>

                {/* Timestamped Status History */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <h3 className="text-base font-semibold text-slate-900">Status History</h3>
                  <ul className="mt-3 space-y-2.5">
                    {selected.statusHistory.map((item) => (
                      <li
                        key={item.id}
                        className="flex items-start gap-2.5 rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs"
                      >
                        <Clock className="mt-0.5 h-3.5 w-3.5 shrink-0 text-indigo-600" />
                        <div>
                          <p className="font-semibold text-slate-800">
                            {item.fromStatus
                              ? `${item.fromStatus} → ${item.toStatus}`
                              : item.toStatus}
                          </p>
                          <p className="text-slate-500">
                            By {item.changedByName} on {formatDateTime(item.changedAt)}
                          </p>
                          {item.internalComment && (
                            <p className="mt-1 text-slate-700">Note: {item.internalComment}</p>
                          )}
                        </div>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>
            )}
          </div>
        )}
      </main>

      <Footer />

      {showScheduleModal && selected && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Schedule Interview</h2>
                <p className="text-xs text-slate-500">
                  Candidate: {selected.candidate.fullName} • {job?.title}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowScheduleModal(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleScheduleInterview} className="mt-4 space-y-4">
              {scheduleError && (
                <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2.5 text-xs text-rose-700">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{scheduleError}</span>
                </div>
              )}
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Interview Title
                  </label>
                  <input
                    type="text"
                    required
                    minLength={3}
                    maxLength={160}
                    value={scheduleForm.title}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, title: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700">Format</label>
                  <select
                    value={scheduleForm.interviewType}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, interviewType: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="ONLINE">Online / Video</option>
                    <option value="ONSITE">Onsite</option>
                    <option value="PHONE">Phone Screen</option>
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Interview Round
                  </label>
                  <select
                    value={scheduleForm.roundType}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, roundType: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="TECHNICAL">Technical</option>
                    <option value="HR">HR</option>
                    <option value="MANAGERIAL">Managerial</option>
                    <option value="FINAL">Final</option>
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Duration (minutes)
                  </label>
                  <input
                    type="number"
                    required
                    min={15}
                    max={480}
                    value={scheduleForm.durationMinutes}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, durationMinutes: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Date &amp; Time ({scheduleForm.timeZone === 'Asia/Kolkata' ? 'IST' : scheduleForm.timeZone})
                  </label>
                  <input
                    type="datetime-local"
                    required
                    value={scheduleForm.scheduledAtLocal}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, scheduledAtLocal: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>

                <div>
                  <label className="block text-xs font-medium text-slate-700">Time Zone</label>
                  <select
                    value={scheduleForm.timeZone}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, timeZone: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    {timeZones.map((tz) => (
                      <option key={tz} value={tz}>
                        {formatTimeZoneOption(tz)}
                      </option>
                    ))}
                  </select>
                </div>

                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    {scheduleForm.interviewType === 'ONSITE'
                      ? 'Onsite Address / Room *'
                      : scheduleForm.interviewType === 'ONLINE'
                        ? 'Meeting Link *'
                        : 'Phone / Contact Details (optional)'}
                  </label>
                  <input
                    type="text"
                    maxLength={500}
                    required={
                      scheduleForm.interviewType === 'ONLINE' ||
                      scheduleForm.interviewType === 'ONSITE'
                    }
                    placeholder={
                      scheduleForm.interviewType === 'ONSITE'
                        ? 'e.g. Bengaluru HQ, Floor 4, Room B'
                        : 'https://meet.google.com/...'
                    }
                    value={scheduleForm.meetingLinkOrLocation}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({
                        ...prev,
                        meetingLinkOrLocation: e.target.value,
                      }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Assign Interviewers (at least one)
                  </label>
                  {staffOptions.length === 0 ? (
                    <p className="mt-1 text-xs text-rose-600">
                      No active interviewers available. Ask an Admin to create an INTERVIEWER user.
                    </p>
                  ) : (
                    <div className="mt-1.5 grid max-h-36 gap-2 overflow-y-auto rounded-xl border border-slate-200 p-3 sm:grid-cols-2">
                      {staffOptions.map((staff) => (
                        <label
                          key={staff.id}
                          className="flex cursor-pointer items-center gap-2 text-xs text-slate-700"
                        >
                          <input
                            type="checkbox"
                            checked={scheduleForm.interviewerUserIds.includes(staff.id)}
                            onChange={() => toggleInterviewer(staff.id)}
                            className="rounded border-slate-300 text-indigo-600"
                          />
                          <span>
                            {staff.fullName}{' '}
                            <span className="text-slate-400">({staff.role})</span>
                          </span>
                        </label>
                      ))}
                    </div>
                  )}
                </div>

                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Candidate Instructions (visible to candidate)
                  </label>
                  <textarea
                    rows={2}
                    maxLength={3000}
                    placeholder="Please prepare a short walkthrough of a recent system you built..."
                    value={scheduleForm.candidateInstructions}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({
                        ...prev,
                        candidateInstructions: e.target.value,
                      }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>

                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Private Internal Notes (hidden from candidate)
                  </label>
                  <textarea
                    rows={2}
                    maxLength={3000}
                    placeholder="Focus areas for the panel..."
                    value={scheduleForm.internalNotes}
                    onChange={(e) =>
                      setScheduleForm((prev) => ({ ...prev, internalNotes: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
                <button
                  type="button"
                  onClick={() => setShowScheduleModal(false)}
                  className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingSchedule || scheduleForm.interviewerUserIds.length === 0}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {savingSchedule && <Loader2 className="h-4 w-4 animate-spin" />}
                  Schedule Interview
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {showOfferModal && selected && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Create Job Offer</h2>
                <p className="text-xs text-slate-500">
                  Candidate: {selected.candidate.fullName} • {job?.title}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowOfferModal(false)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleCreateOffer} className="mt-4 space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Offered Job Title
                  </label>
                  <input
                    type="text"
                    required
                    minLength={2}
                    maxLength={160}
                    value={offerForm.jobTitle}
                    onChange={(e) => setOfferForm((p) => ({ ...p, jobTitle: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Compensation Amount
                  </label>
                  <input
                    type="number"
                    required
                    min="0.01"
                    step="0.01"
                    value={offerForm.compensationAmount}
                    onChange={(e) =>
                      setOfferForm((p) => ({ ...p, compensationAmount: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="block text-xs font-medium text-slate-700">Currency</label>
                    <input
                      type="text"
                      required
                      maxLength={3}
                      value={offerForm.compensationCurrency}
                      onChange={(e) =>
                        setOfferForm((p) => ({
                          ...p,
                          compensationCurrency: e.target.value.toUpperCase(),
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm uppercase"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700">Frequency</label>
                    <select
                      value={offerForm.compensationFrequency}
                      onChange={(e) =>
                        setOfferForm((p) => ({ ...p, compensationFrequency: e.target.value }))
                      }
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-sm"
                    >
                      <option value="ANNUAL">Annual</option>
                      <option value="MONTHLY">Monthly</option>
                      <option value="HOURLY">Hourly</option>
                    </select>
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Employment Type
                  </label>
                  <select
                    value={offerForm.employmentType}
                    onChange={(e) =>
                      setOfferForm((p) => ({ ...p, employmentType: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="FULL_TIME">Full Time</option>
                    <option value="PART_TIME">Part Time</option>
                    <option value="CONTRACT">Contract</option>
                    <option value="INTERNSHIP">Internship</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Work Mode</label>
                  <select
                    value={offerForm.workMode}
                    onChange={(e) => setOfferForm((p) => ({ ...p, workMode: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="ONSITE">Onsite</option>
                    <option value="HYBRID">Hybrid</option>
                    <option value="REMOTE">Remote</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Start Date</label>
                  <input
                    type="date"
                    required
                    value={offerForm.startDate}
                    onChange={(e) => setOfferForm((p) => ({ ...p, startDate: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Expiration Date
                  </label>
                  <input
                    type="date"
                    required
                    value={offerForm.expirationDate}
                    onChange={(e) =>
                      setOfferForm((p) => ({ ...p, expirationDate: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Offer Terms &amp; Benefits (visible to candidate)
                  </label>
                  <textarea
                    rows={2}
                    maxLength={4000}
                    placeholder="Health benefits, PTO policy, relocation or equipment stipend..."
                    value={offerForm.terms}
                    onChange={(e) => setOfferForm((p) => ({ ...p, terms: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Private Internal Notes (hidden from candidate)
                  </label>
                  <textarea
                    rows={2}
                    maxLength={3000}
                    placeholder="Compensation band approval reference..."
                    value={offerForm.internalNotes}
                    onChange={(e) =>
                      setOfferForm((p) => ({ ...p, internalNotes: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <label className="flex items-center gap-2 text-xs font-medium text-slate-700 sm:col-span-2">
                  <input
                    type="checkbox"
                    checked={offerForm.sendImmediately}
                    onChange={(e) =>
                      setOfferForm((p) => ({ ...p, sendImmediately: e.target.checked }))
                    }
                    className="rounded border-slate-300 text-indigo-600"
                  />
                  Send offer to candidate immediately (otherwise saves as DRAFT)
                </label>
              </div>
              <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
                <button
                  type="button"
                  onClick={() => setShowOfferModal(false)}
                  className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingOffer}
                  className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-60"
                >
                  {savingOffer && <Loader2 className="h-4 w-4 animate-spin" />}
                  {offerForm.sendImmediately ? 'Create & Send Offer' : 'Save Draft Offer'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
