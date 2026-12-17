import {
  AlertCircle,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  Clock,
  Download,
  ExternalLink,
  FileText,
  Loader2,
  Lock,
  MapPin,
  Play,
  User,
  Video,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import {
  formatDateTime,
  formatEnumLabel,
  getInterviewStatusBadge,
  getRecommendationBadge,
} from '../../utils/formatters';
import { getEvaluationBadgeInfo } from '../../utils/interviewerHelpers';

export default function InterviewerInterviewDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [interview, setInterview] = useState(null);
  const [loading, setLoading] = useState(true);
  const [updatingStatus, setUpdatingStatus] = useState(false);
  const [downloadingResume, setDownloadingResume] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getInterviewDetail(id);
      setInterview(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load interview details.').message);
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

  const handleStatusChange = async (nextStatus) => {
    if (!interview) return;
    setError('');
    setNotice('');
    setUpdatingStatus(true);
    try {
      const res = await recruitmentApi.updateAssignedInterviewStatus(interview.id, {
        status: nextStatus,
      });
      if (res?.data) {
        setInterview(res.data);
      }
      setNotice(`Interview marked as ${formatEnumLabel(nextStatus)}.`);
    } catch (err) {
      setError(extractApiError(err, 'Unable to update interview status.').message);
    } finally {
      setUpdatingStatus(false);
    }
  };

  const handleDownloadResume = async () => {
    if (!interview?.resumeId) return;
    setError('');
    setDownloadingResume(true);
    try {
      await recruitmentApi.downloadResume(
        interview.resumeId,
        interview.resumeFileName || 'candidate-resume.pdf'
      );
    } catch (err) {
      setError(extractApiError(err, 'Unable to download candidate resume.').message);
    } finally {
      setDownloadingResume(false);
    }
  };

  const evalInfo = interview ? getEvaluationBadgeInfo(interview, user?.id) : null;
  const isHttpLink =
    interview?.meetingLinkOrLocation &&
    /^https?:\/\//i.test(interview.meetingLinkOrLocation.trim());

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 space-y-6 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to="/interviewer/interviews"
            className="text-sm font-semibold text-indigo-600 hover:text-indigo-700"
          >
            &larr; Back to My Interviews
          </Link>
          {interview && interview.status !== 'CANCELLED' && user?.role === 'INTERVIEWER' && (
            <Link
              to={`/interviewer/interviews/${interview.id}/evaluate`}
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white shadow-xs hover:bg-indigo-700"
            >
              <ClipboardCheck className="h-4 w-4" />
              {evalInfo?.status === 'SUBMITTED'
                ? 'View Submitted Evaluation'
                : evalInfo?.status === 'DRAFT'
                  ? 'Continue Evaluation Draft'
                  : 'Evaluate Candidate'}
            </Link>
          )}
        </div>

        {(error || notice) && (
          <div className="space-y-2">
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

        {loading ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading interview details...
          </div>
        ) : !interview ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600">
            Interview details could not be loaded.
          </div>
        ) : (
          <>
            {/* Interview Summary Header */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                <div>
                  <div className="flex flex-wrap items-center gap-2.5">
                    <h1 className="text-2xl font-bold text-slate-900">{interview.title}</h1>
                    <span
                      className={`rounded-full border px-3 py-0.5 text-xs font-semibold ${getInterviewStatusBadge(
                        interview.status
                      )}`}
                    >
                      {formatEnumLabel(interview.status)}
                    </span>
                    <span className="rounded-full bg-violet-50 px-3 py-0.5 text-xs font-semibold text-violet-700">
                      {formatEnumLabel(interview.roundType)} Round
                    </span>
                    {evalInfo && (
                      <span
                        className={`rounded-full border px-3 py-0.5 text-xs font-semibold ${evalInfo.classes}`}
                      >
                        {evalInfo.label}
                      </span>
                    )}
                  </div>
                  <p className="mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600">
                    <span className="inline-flex items-center gap-1.5 font-medium text-slate-800">
                      <Briefcase className="h-4 w-4 text-indigo-600" />
                      {interview.jobTitle}
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Building2 className="h-4 w-4 text-slate-400" />
                      {interview.companyName}
                    </span>
                  </p>
                </div>

                {/* Status Actions */}
                {interview.status !== 'CANCELLED' && interview.status !== 'COMPLETED' && (
                  <div className="flex flex-wrap gap-2">
                    {interview.status !== 'IN_PROGRESS' && (
                      <button
                        type="button"
                        disabled={updatingStatus}
                        onClick={() => handleStatusChange('IN_PROGRESS')}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-sky-200 bg-sky-50 px-3.5 py-2 text-xs font-semibold text-sky-700 hover:bg-sky-100 disabled:opacity-60"
                      >
                        <Play className="h-3.5 w-3.5" />
                        Start Interview
                      </button>
                    )}
                    <button
                      type="button"
                      disabled={updatingStatus}
                      onClick={() => handleStatusChange('COMPLETED')}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-100 disabled:opacity-60"
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      Mark Completed
                    </button>
                  </div>
                )}
              </div>

              <div className="mt-5 grid gap-3 rounded-xl bg-slate-50 p-4 text-xs text-slate-700 sm:grid-cols-2 lg:grid-cols-4">
                <div className="flex items-start gap-2">
                  <Calendar className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Scheduled Date &amp; Time</p>
                    <p className="mt-0.5">{interview.scheduledDisplay}</p>
                  </div>
                </div>
                <div className="flex items-start gap-2">
                  <Clock className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Duration</p>
                    <p className="mt-0.5">{interview.durationMinutes} minutes</p>
                  </div>
                </div>
                <div className="flex items-start gap-2">
                  <Video className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <p className="font-semibold text-slate-900">Interview Mode</p>
                    <p className="mt-0.5">{formatEnumLabel(interview.interviewType)}</p>
                  </div>
                </div>
                <div className="flex items-start gap-2">
                  <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div className="min-w-0">
                    <p className="font-semibold text-slate-900">Meeting Link / Location</p>
                    {interview.meetingLinkOrLocation ? (
                      isHttpLink ? (
                        <a
                          href={interview.meetingLinkOrLocation}
                          target="_blank"
                          rel="noreferrer"
                          className="mt-0.5 inline-flex items-center gap-1 break-all font-semibold text-indigo-600 hover:underline"
                        >
                          Join Meeting
                          <ExternalLink className="h-3 w-3 shrink-0" />
                        </a>
                      ) : (
                        <p className="mt-0.5 break-all">{interview.meetingLinkOrLocation}</p>
                      )
                    ) : (
                      <p className="mt-0.5 text-slate-400">Not specified</p>
                    )}
                  </div>
                </div>
              </div>

              {interview.candidateInstructions && (
                <div className="mt-4 rounded-xl bg-indigo-50/60 p-3.5 text-xs text-slate-700">
                  <strong>Candidate Instructions: </strong>
                  {interview.candidateInstructions}
                </div>
              )}

              {interview.internalNotes && (
                <div className="mt-3 rounded-xl border border-amber-100 bg-amber-50/60 p-3.5 text-xs text-amber-900">
                  <strong>Internal Panel Brief (Private): </strong>
                  {interview.internalNotes}
                </div>
              )}
            </section>

            {/* Candidate Info + Job Info */}
            <section className="grid gap-6 lg:grid-cols-2">
              {/* Candidate Profile & Resume */}
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-center gap-3">
                    <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
                      <User className="h-5 w-5" />
                    </div>
                    <div>
                      <h2 className="text-base font-bold text-slate-900">
                        {interview.candidateName}
                      </h2>
                      <p className="text-xs text-slate-500">{interview.candidateEmail}</p>
                    </div>
                  </div>

                  {interview.resumeId && (
                    <button
                      type="button"
                      disabled={downloadingResume}
                      onClick={handleDownloadResume}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-60"
                    >
                      {downloadingResume ? (
                        <Loader2 className="h-3.5 w-3.5 animate-spin" />
                      ) : (
                        <Download className="h-3.5 w-3.5" />
                      )}
                      Download Resume
                    </button>
                  )}
                </div>

                <dl className="mt-4 grid gap-3 rounded-xl bg-slate-50 p-4 text-xs sm:grid-cols-2">
                  <div>
                    <dt className="font-semibold text-slate-500">Headline</dt>
                    <dd className="mt-0.5 text-slate-800">
                      {interview.candidateHeadline || 'Not provided'}
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-slate-500">Location</dt>
                    <dd className="mt-0.5 text-slate-800">
                      {interview.candidateLocation || 'Not provided'}
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-slate-500">Experience</dt>
                    <dd className="mt-0.5 text-slate-800">
                      {interview.candidateYearsOfExperience ?? 0} years
                    </dd>
                  </div>
                  <div>
                    <dt className="font-semibold text-slate-500">Resume File</dt>
                    <dd className="mt-0.5 flex items-center gap-1 text-slate-800">
                      <FileText className="h-3.5 w-3.5 text-slate-400" />
                      {interview.resumeFileName || 'No resume attached'}
                    </dd>
                  </div>
                </dl>

                <div className="mt-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Candidate Skills
                  </h3>
                  {!interview.candidateSkills?.length ? (
                    <p className="mt-1.5 text-xs text-slate-500">No skills listed.</p>
                  ) : (
                    <div className="mt-2 flex flex-wrap gap-1.5">
                      {interview.candidateSkills.map((skill) => (
                        <span
                          key={skill}
                          className="rounded-full bg-indigo-50 px-2.5 py-0.5 text-xs font-medium text-indigo-700"
                        >
                          {skill}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              {/* Job Description & Required Skills */}
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center gap-3">
                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600">
                    <Briefcase className="h-5 w-5" />
                  </div>
                  <div>
                    <h2 className="text-base font-bold text-slate-900">{interview.jobTitle}</h2>
                    <p className="text-xs text-slate-500">
                      {[interview.companyName, interview.jobDepartment, interview.jobLocation]
                        .filter(Boolean)
                        .join(' • ')}
                    </p>
                  </div>
                </div>

                <div className="mt-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Job Description
                  </h3>
                  <p className="mt-1.5 max-h-40 overflow-y-auto whitespace-pre-line rounded-xl bg-slate-50 p-3.5 text-xs leading-relaxed text-slate-700">
                    {interview.jobDescription || 'No job description provided.'}
                  </p>
                </div>

                <div className="mt-4">
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Required Skills
                  </h3>
                  {!interview.requiredSkills?.length ? (
                    <p className="mt-1.5 text-xs text-slate-500">No required skills listed.</p>
                  ) : (
                    <div className="mt-2 flex flex-wrap gap-1.5">
                      {interview.requiredSkills.map((skill) => (
                        <span
                          key={skill}
                          className="rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-medium text-emerald-700"
                        >
                          {skill}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </section>

            {/* Panel Evaluations & History */}
            <section className="grid gap-6 lg:grid-cols-2">
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <div className="flex items-center justify-between">
                  <h2 className="text-base font-bold text-slate-900">
                    Evaluations ({interview.feedbacks?.length || 0})
                  </h2>
                  <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-2.5 py-0.5 text-[11px] font-semibold text-amber-800">
                    <Lock className="h-3 w-3" />
                    Staff Private
                  </span>
                </div>

                {!interview.feedbacks?.length ? (
                  <p className="mt-4 text-xs text-slate-500">No evaluations recorded yet.</p>
                ) : (
                  <div className="mt-4 space-y-3">
                    {interview.feedbacks.map((fb) => (
                      <div
                        key={fb.id}
                        className="rounded-xl border border-slate-200 bg-slate-50 p-4 text-xs"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="font-semibold text-slate-900">
                            {fb.interviewerName} • Overall {fb.overallRating}/5
                          </span>
                          <div className="flex items-center gap-1.5">
                            {fb.status === 'DRAFT' && (
                              <span className="rounded-full border border-sky-200 bg-sky-50 px-2 py-0.5 text-[10px] font-semibold text-sky-700">
                                DRAFT
                              </span>
                            )}
                            {fb.recommendation && (
                              <span
                                className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getRecommendationBadge(
                                  fb.recommendation
                                )}`}
                              >
                                {formatEnumLabel(fb.recommendation)}
                              </span>
                            )}
                          </div>
                        </div>
                        <p className="mt-2 text-slate-700">
                          {fb.summaryComments || 'Draft saved without summary comments yet.'}
                        </p>
                        <p className="mt-1.5 text-[11px] text-slate-400">
                          Updated {formatDateTime(fb.updatedAt)}
                        </p>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="text-base font-bold text-slate-900">Interview Timeline</h2>
                {!interview.history?.length ? (
                  <p className="mt-4 text-xs text-slate-500">No timeline entries yet.</p>
                ) : (
                  <div className="mt-4 space-y-2.5">
                    {interview.history.map((h) => (
                      <div
                        key={h.id}
                        className="rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs"
                      >
                        <div className="flex items-center justify-between">
                          <span className="font-semibold text-slate-900">
                            {formatEnumLabel(h.action)}
                          </span>
                          <span className="text-[11px] text-slate-400">
                            {formatDateTime(h.changedAt)}
                          </span>
                        </div>
                        <p className="mt-1 text-slate-600">
                          By {h.changedByName}
                          {h.reason ? ` — ${h.reason}` : ''}
                        </p>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </section>
          </>
        )}
      </main>

      <Footer />
    </div>
  );
}
