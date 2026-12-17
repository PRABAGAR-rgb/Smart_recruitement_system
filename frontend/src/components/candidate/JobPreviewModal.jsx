import {
  AlertCircle,
  Bookmark,
  Building2,
  Calendar,
  CheckCircle2,
  Clock,
  ExternalLink,
  FileText,
  Loader2,
  MapPin,
  Send,
  Users,
  X,
} from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';
import { formatDate, formatEnumLabel, formatSalaryRange } from '../../utils/formatters';

export default function JobPreviewModal({
  jobId,
  isCandidate,
  isSaved,
  isApplied,
  savingBookmark,
  onToggleSave,
  onClose,
}) {
  const [job, setJob] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const modalRef = useRef(null);
  const previousFocusRef = useRef(null);

  useEffect(() => {
    if (!jobId) return undefined;
    let active = true;
    setLoading(true);
    setError('');
    setJob(null);

    recruitmentApi
      .getPublishedJob(jobId)
      .then((res) => {
        if (active) setJob(res?.data || null);
      })
      .catch((err) => {
        if (active) {
          setError(
            extractApiError(
              err,
              'This job opening is no longer available or could not be loaded.'
            ).message
          );
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [jobId]);

  useEffect(() => {
    if (!jobId) return undefined;
    previousFocusRef.current = document.activeElement;
    const prevOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const focusTimer = window.setTimeout(() => {
      modalRef.current?.focus();
    }, 0);

    const handleKeyDown = (e) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = prevOverflow;
      if (previousFocusRef.current && typeof previousFocusRef.current.focus === 'function') {
        previousFocusRef.current.focus();
      }
    };
  }, [jobId, onClose]);

  if (!jobId) return null;

  const salary = job
    ? formatSalaryRange(job.minSalary, job.maxSalary, job.currency || '', job.salaryPeriod || '')
    : null;
  const todayIso = new Date().toISOString().slice(0, 10);
  const isExpired = Boolean(job?.applicationDeadline && job.applicationDeadline < todayIso);
  const isUnavailable = Boolean(job && (job.status !== 'OPEN' || isExpired));

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="job-preview-title"
      onClick={onClose}
    >
      <div
        ref={modalRef}
        tabIndex={-1}
        style={{ width: 'min(900px, calc(100vw - 32px))' }}
        className="flex max-h-[85vh] flex-col overflow-hidden rounded-2xl bg-white shadow-2xl focus:outline-none"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex shrink-0 items-start justify-between gap-4 border-b border-slate-200 px-5 py-4 sm:px-6">
          <div className="min-w-0">
            <p className="text-xs font-semibold uppercase tracking-wide text-indigo-600">
              Job Details Preview
            </p>
            <h2
              id="job-preview-title"
              className="mt-0.5 truncate text-xl font-bold text-slate-900"
            >
              {loading ? 'Loading job details...' : job?.title || 'Job Unavailable'}
            </h2>
            {job && (
              <div className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-slate-600">
                <span className="inline-flex items-center gap-1 font-medium text-slate-800">
                  <Building2 className="h-3.5 w-3.5 text-indigo-600" />
                  {job.company?.name}
                </span>
                {job.department && <span>• {job.department}</span>}
                <span className="inline-flex items-center gap-1">
                  <MapPin className="h-3.5 w-3.5 text-slate-400" />
                  {job.location}
                </span>
              </div>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close job preview"
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-700"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Body */}
        <div className="min-h-0 flex-1 overflow-y-auto px-5 py-5 sm:px-6">
          {loading ? (
            <div className="flex items-center justify-center py-20 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading full job details...
            </div>
          ) : error || !job ? (
            <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
              <div className="flex items-center gap-2 font-semibold">
                <AlertCircle className="h-5 w-5 shrink-0" />
                <span>Job Unavailable</span>
              </div>
              <p className="mt-1.5 text-xs">
                {error || 'This job opening is closed, expired, or no longer published.'}
              </p>
            </div>
          ) : (
            <div className="space-y-6">
              {isUnavailable && (
                <div className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-800">
                  <strong className="font-semibold">
                    {isExpired ? 'Application Deadline Passed: ' : 'Applications Closed: '}
                  </strong>
                  {isExpired
                    ? `This opening closed on ${formatDate(job.applicationDeadline)}.`
                    : 'This opening is currently closed or unavailable for new applications.'}
                </div>
              )}

              {/* Metadata Pills */}
              <div className="flex flex-wrap gap-2 text-xs font-medium text-slate-700">
                <span className="rounded-lg bg-indigo-50 px-3 py-1.5 font-semibold text-indigo-700">
                  {formatEnumLabel(job.workMode)}
                </span>
                <span className="inline-flex items-center gap-1 rounded-lg bg-slate-100 px-3 py-1.5">
                  <Clock className="h-3.5 w-3.5 text-slate-500" />
                  {formatEnumLabel(job.employmentType)}
                </span>
                <span className="rounded-lg bg-slate-100 px-3 py-1.5">
                  {job.maxExperience != null && job.maxExperience > (job.minExperience ?? 0)
                    ? `${job.minExperience ?? 0}–${job.maxExperience} yrs experience`
                    : `${job.minExperience ?? 0}+ yrs experience`}
                  {job.experienceLevel ? ` (${job.experienceLevel})` : ''}
                </span>
                {job.vacancies > 0 && (
                  <span className="inline-flex items-center gap-1 rounded-lg bg-emerald-50 px-3 py-1.5 text-emerald-800">
                    <Users className="h-3.5 w-3.5" />
                    {job.vacancies} {job.vacancies === 1 ? 'Vacancy' : 'Vacancies'}
                  </span>
                )}
                {salary && (
                  <span className="rounded-lg bg-slate-100 px-3 py-1.5 font-semibold text-slate-800">
                    {salary}
                    {job.salaryNegotiable ? ' · Negotiable' : ''}
                  </span>
                )}
                {job.openingDate && (
                  <span className="inline-flex items-center gap-1 rounded-lg bg-slate-100 px-3 py-1.5">
                    <Calendar className="h-3.5 w-3.5 text-slate-500" />
                    Opens {formatDate(job.openingDate)}
                  </span>
                )}
                {job.applicationDeadline && (
                  <span
                    className={`inline-flex items-center gap-1 rounded-lg px-3 py-1.5 ${
                      isExpired ? 'bg-rose-50 text-rose-700' : 'bg-amber-50 text-amber-800'
                    }`}
                  >
                    <Calendar className="h-3.5 w-3.5" />
                    {isExpired ? 'Expired ' : 'Closes '}
                    {formatDate(job.applicationDeadline)}
                  </span>
                )}
              </div>

              {/* Description */}
              <div>
                <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Role Description
                </h3>
                <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                  {job.description}
                </p>
              </div>

              {/* Responsibilities */}
              {job.responsibilities && (
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Key Responsibilities
                  </h3>
                  <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                    {job.responsibilities}
                  </p>
                </div>
              )}

              {/* Required & Preferred Skills */}
              {job.requiredSkills?.length > 0 && (
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Required Skills
                  </h3>
                  <div className="mt-2 flex flex-wrap gap-2">
                    {job.requiredSkills.map((skill) => (
                      <span
                        key={skill}
                        className="rounded-xl border border-indigo-100 bg-indigo-50/70 px-3 py-1 text-xs font-semibold text-indigo-700"
                      >
                        {skill}
                      </span>
                    ))}
                  </div>
                </div>
              )}

              {job.preferredSkills?.length > 0 && (
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Preferred Skills
                  </h3>
                  <div className="mt-2 flex flex-wrap gap-2">
                    {job.preferredSkills.map((skill) => (
                      <span
                        key={skill}
                        className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-1 text-xs font-medium text-slate-700"
                      >
                        {skill}
                      </span>
                    ))}
                  </div>
                </div>
              )}

              {/* Qualifications */}
              {(job.qualifications || job.educationalQualification) && (
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Qualifications
                  </h3>
                  <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                    {job.qualifications || job.educationalQualification}
                  </p>
                </div>
              )}

              {/* Benefits */}
              {job.benefits && (
                <div>
                  <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Benefits &amp; Perks
                  </h3>
                  <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                    {job.benefits}
                  </p>
                </div>
              )}

              {/* Application Requirements & Screening Questions */}
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                <div className="flex items-start gap-2.5">
                  <FileText className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
                  <div>
                    <h3 className="text-xs font-semibold uppercase tracking-wide text-slate-700">
                      Application Requirements
                    </h3>
                    <p className="mt-1 text-xs text-slate-600">
                      <strong>Resume-only application:</strong> Only one PDF resume (max 5 MB) is
                      required to apply. No cover letter or extra documents are required.
                    </p>
                  </div>
                </div>

                {job.screeningQuestions?.length > 0 && (
                  <div className="mt-3 border-t border-slate-200 pt-3">
                    <h4 className="text-xs font-semibold uppercase tracking-wide text-slate-600">
                      Screening Questions
                    </h4>
                    <ul className="mt-1.5 list-disc space-y-1 pl-5 text-xs text-slate-700">
                      {job.screeningQuestions.map((q, idx) => (
                        <li key={`${idx}-${q}`}>{q}</li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            </div>
          )}
        </div>

        {/* Footer Actions */}
        <div className="flex shrink-0 flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              Close
            </button>
            {job && (
              <Link
                to={`/jobs/${job.id}`}
                className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600 hover:text-indigo-600"
              >
                <ExternalLink className="h-3.5 w-3.5" />
                Open Full Page
              </Link>
            )}
          </div>

          {job && (
            <div className="flex flex-wrap items-center gap-2">
              {isCandidate && (
                <button
                  type="button"
                  disabled={savingBookmark || (isUnavailable && !isSaved)}
                  onClick={(e) => onToggleSave(e, job)}
                  className={`inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold transition ${
                    isSaved
                      ? 'border-indigo-300 bg-indigo-50 text-indigo-700 hover:bg-indigo-100'
                      : 'border-slate-300 bg-white text-slate-700 hover:border-indigo-200 hover:text-indigo-600 disabled:opacity-50'
                  }`}
                >
                  <Bookmark className={`h-3.5 w-3.5 ${isSaved ? 'fill-current' : ''}`} />
                  {isSaved ? 'Saved' : 'Save job'}
                </button>
              )}

              {isApplied ? (
                <Link
                  to="/candidate/applications"
                  className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  Applied · My Applications
                </Link>
              ) : isUnavailable ? (
                <button
                  type="button"
                  disabled
                  className="cursor-not-allowed rounded-xl bg-slate-200 px-4 py-2 text-xs font-semibold text-slate-500"
                >
                  {isExpired ? 'Expired' : 'Closed'}
                </button>
              ) : (
                <Link
                  to={`/jobs/${job.id}/apply`}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700"
                >
                  <Send className="h-3.5 w-3.5" />
                  Apply Now
                </Link>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
