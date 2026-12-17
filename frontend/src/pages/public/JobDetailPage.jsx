import {
  AlertCircle,
  ArrowLeft,
  Bookmark,
  Building2,
  Calendar,
  CheckCircle2,
  Clock,
  Flag,
  Loader2,
  MapPin,
  Send,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import {
  formatCandidateStageLabel,
  formatDate,
  formatEnumLabel,
  formatSalaryRange,
  getStageBadge,
} from '../../utils/formatters';

export default function JobDetailPage() {
  const { id } = useParams();
  const { isAuthenticated, user } = useAuth();
  const isCandidate = isAuthenticated && user?.role === 'CANDIDATE';

  const [job, setJob] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [savedJob, setSavedJob] = useState(false);
  const [savingBookmark, setSavingBookmark] = useState(false);
  const [saveNotice, setSaveNotice] = useState('');
  const [existingApp, setExistingApp] = useState(null);
  const [applyError, setApplyError] = useState('');
  const [reportOpen, setReportOpen] = useState(false);
  const [reportReason, setReportReason] = useState('');
  const [reportBusy, setReportBusy] = useState(false);
  const [reportStatus, setReportStatus] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const res = await recruitmentApi.getPublishedJob(id);
        if (active) setJob(res?.data || null);

        if (isCandidate) {
          const [appsRes, savedRes] = await Promise.all([
            recruitmentApi.listCandidateApplications(),
            recruitmentApi.listSavedJobs(),
          ]);
          if (active) {
            const match = (appsRes?.data || []).find((a) => String(a.jobId) === String(id));
            setExistingApp(match || null);

            const isBookmarked = (savedRes?.data || []).some(
              (item) => String(item.job?.id) === String(id)
            );
            setSavedJob(isBookmarked);
          }
        }
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Job opening could not be loaded.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [id, isCandidate]);

  const handleToggleSaveJob = async () => {
    if (!isCandidate || savingBookmark || !job) return;
    setSavingBookmark(true);
    setApplyError('');
    setSaveNotice('');
    try {
      if (savedJob) {
        await recruitmentApi.removeSavedJob(job.id);
        setSavedJob(false);
        setSaveNotice('Removed from your Saved Jobs.');
      } else {
        await recruitmentApi.saveJob(job.id);
        setSavedJob(true);
        setSaveNotice('Job saved to your Saved Jobs.');
      }
    } catch (err) {
      setApplyError(extractApiError(err, 'Unable to update saved jobs.').message);
    } finally {
      setSavingBookmark(false);
    }
  };

  const todayIso = new Date().toISOString().slice(0, 10);
  const isExpired = Boolean(job?.applicationDeadline && job.applicationDeadline < todayIso);
  const isJobClosedOrUnavailable = Boolean(job && (job.status !== 'OPEN' || isExpired));

  const salary = job
    ? formatSalaryRange(job.minSalary, job.maxSalary, job.currency || '', job.salaryPeriod || '')
    : null;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <Link
          to="/jobs"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 transition hover:text-indigo-600"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to all jobs
        </Link>

        {loading ? (
          <div className="mt-6 flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading job details...
          </div>
        ) : error || !job ? (
          <div className="mt-6 flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
            <AlertCircle className="h-5 w-5 shrink-0" />
            <span>{error || 'Job not found.'}</span>
          </div>
        ) : (
          <div className="mt-6 grid gap-8 lg:grid-cols-12">
            <div className="space-y-6 lg:col-span-7">
              <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h1 className="text-2xl font-bold tracking-tight text-slate-900">{job.title}</h1>
                    <div className="mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600">
                      <span className="inline-flex items-center gap-1.5 font-medium text-slate-800">
                        <Building2 className="h-4 w-4 text-indigo-600" />
                        {job.company?.name}
                      </span>
                      {job.department && <span>• {job.department}</span>}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                      {formatEnumLabel(job.workMode)}
                    </span>
                    {isCandidate && (
                      <button
                        type="button"
                        disabled={savingBookmark}
                        onClick={handleToggleSaveJob}
                        className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold transition ${
                          savedJob
                            ? 'border-indigo-300 bg-indigo-50 text-indigo-700'
                            : 'border-slate-200 bg-white text-slate-600 hover:border-indigo-200 hover:text-indigo-600'
                        }`}
                      >
                        <Bookmark className={`h-3.5 w-3.5 ${savedJob ? 'fill-current' : ''}`} />
                        {savedJob ? 'Saved' : 'Save job'}
                      </button>
                    )}
                  </div>
                </div>
                {saveNotice && (
                  <div className="mt-3 flex items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-2 text-xs text-emerald-800">
                    <span>{saveNotice}</span>
                    <Link to="/candidate/saved-jobs" className="font-semibold underline">
                      View Saved Jobs
                    </Link>
                  </div>
                )}

                <div className="mt-5 flex flex-wrap gap-3 border-y border-slate-100 py-4 text-xs font-medium text-slate-600">
                  <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
                    <MapPin className="h-3.5 w-3.5" />
                    {job.location}
                  </span>
                  <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
                    <Clock className="h-3.5 w-3.5" />
                    {formatEnumLabel(job.employmentType)}
                  </span>
                  <span className="rounded-lg bg-slate-100 px-3 py-1.5">
                    {job.maxExperience != null && job.maxExperience > (job.minExperience ?? 0)
                      ? `${job.minExperience ?? 0}–${job.maxExperience} years experience`
                      : `${job.minExperience ?? 0}+ years experience`}
                    {job.experienceLevel ? ` (${job.experienceLevel})` : ''}
                  </span>
                  {job.vacancies > 0 && (
                    <span className="rounded-lg bg-emerald-50 px-3 py-1.5 text-emerald-800">
                      {job.vacancies} {job.vacancies === 1 ? 'Vacancy' : 'Vacancies'}
                    </span>
                  )}
                  {job.educationalQualification && (
                    <span className="rounded-lg bg-slate-100 px-3 py-1.5">
                      {job.educationalQualification}
                    </span>
                  )}
                  {salary && (
                    <span className="rounded-lg bg-slate-100 px-3 py-1.5">
                      {salary}
                      {job.salaryNegotiable ? ' · Negotiable' : ''}
                    </span>
                  )}
                  {job.applicationDeadline && (
                    <span className="inline-flex items-center gap-1.5 rounded-lg bg-amber-50 px-3 py-1.5 text-amber-800">
                      <Calendar className="h-3.5 w-3.5" />
                      Closes {formatDate(job.applicationDeadline)}
                    </span>
                  )}
                </div>

                {job.requiredSkills?.length > 0 && (
                  <div className="mt-6">
                    <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                      Required Skills
                    </h2>
                    <div className="mt-2.5 flex flex-wrap gap-2">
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
                  <div className="mt-5">
                    <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                      Preferred Skills
                    </h2>
                    <div className="mt-2.5 flex flex-wrap gap-2">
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

                <div className="mt-6 space-y-5">
                  <div>
                    <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                      Role Description
                    </h2>
                    <p className="mt-2.5 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                      {job.description}
                    </p>
                  </div>

                  {job.responsibilities && (
                    <div>
                      <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                        Key Responsibilities
                      </h2>
                      <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                        {job.responsibilities}
                      </p>
                    </div>
                  )}

                  {(job.qualifications || job.educationalQualification) && (
                    <div>
                      <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                        Qualifications
                      </h2>
                      <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                        {job.qualifications || job.educationalQualification}
                      </p>
                    </div>
                  )}

                  {job.benefits && (
                    <div>
                      <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                        Benefits &amp; Perks
                      </h2>
                      <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                        {job.benefits}
                      </p>
                    </div>
                  )}

                  <div className="rounded-xl border border-slate-200 bg-slate-50 p-4">
                    <h2 className="text-xs font-semibold uppercase tracking-wide text-slate-600">
                      Application Requirements
                    </h2>
                    <p className="mt-1 text-xs text-slate-600">
                      <strong>Resume-only application:</strong> Upload or select one PDF resume
                      (max 5 MB) to apply. No cover letter or extra documents are required.
                    </p>
                  </div>

                  {job.screeningQuestions?.length > 0 && (
                    <div>
                      <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                        Screening Questions
                      </h2>
                      <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
                        {job.screeningQuestions.map((question, idx) => (
                          <li key={`${idx}-${question}`}>{question}</li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>

                {job.responsibilities && (
                  <div className="mt-6">
                    <h2 className="text-sm font-semibold uppercase tracking-wide text-slate-500">
                      Key Responsibilities
                    </h2>
                    <p className="mt-2.5 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                      {job.responsibilities}
                    </p>
                  </div>
                )}

                {isAuthenticated && (
                  <div className="mt-6 border-t border-slate-100 pt-4">
                    {!reportOpen ? (
                      <button
                        type="button"
                        onClick={() => setReportOpen(true)}
                        className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 hover:text-rose-600"
                      >
                        <Flag className="h-3.5 w-3.5" />
                        Report inappropriate or misleading job listing
                      </button>
                    ) : (
                      <div className="rounded-xl border border-slate-200 bg-slate-50 p-3.5">
                        <p className="text-xs font-semibold text-slate-700">
                          Report Job for Super Admin Review
                        </p>
                        <textarea
                          rows={2}
                          value={reportReason}
                          onChange={(e) => setReportReason(e.target.value)}
                          placeholder="Describe the issue (minimum 5 characters)..."
                          className="mt-2 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs"
                        />
                        {reportStatus && (
                          <p className="mt-1.5 text-xs text-slate-600">{reportStatus}</p>
                        )}
                        <div className="mt-2 flex items-center gap-2">
                          <button
                            type="button"
                            disabled={reportBusy || reportReason.trim().length < 5}
                            onClick={async () => {
                              setReportBusy(true);
                              setReportStatus('');
                              try {
                                await governanceApi.reportPublicJob(job.id, reportReason.trim());
                                setReportStatus('Thank you. This listing has been flagged for Super Admin review.');
                                setReportReason('');
                              } catch (err) {
                                setReportStatus(extractApiError(err, 'Unable to submit report.').message);
                              } finally {
                                setReportBusy(false);
                              }
                            }}
                            className="rounded-lg bg-rose-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-rose-700 disabled:opacity-50"
                          >
                            {reportBusy ? 'Submitting...' : 'Submit Report'}
                          </button>
                          <button
                            type="button"
                            onClick={() => setReportOpen(false)}
                            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-600"
                          >
                            Close
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                )}
              </div>
            </div>

            {/* Application Sidebar */}
            <div className="lg:col-span-5">
              <div className="sticky top-24 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="text-lg font-semibold text-slate-900">Apply for this role</h2>

                {!isAuthenticated ? (
                  <div className="mt-4 space-y-4">
                    <p className="text-sm text-slate-600">
                      Sign in with a Candidate account to attach your PDF resume and submit an
                      application.
                    </p>
                    <Link
                      to="/login"
                      state={{ from: { pathname: `/jobs/${id}/apply` } }}
                      className="flex w-full items-center justify-center rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700"
                    >
                      Sign In to Apply
                    </Link>
                    <Link
                      to="/register"
                      className="flex w-full items-center justify-center rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 transition hover:bg-slate-50"
                    >
                      Create Candidate Account
                    </Link>
                  </div>
                ) : !isCandidate ? (
                  <p className="mt-3 text-sm text-slate-600">
                    You are signed in as <strong>{user.role}</strong>. Switch to a Candidate account
                    to apply for jobs.
                  </p>
                ) : existingApp ? (
                  <div className="mt-4 space-y-4">
                    <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800">
                      <div className="flex items-center gap-2 font-semibold">
                        <CheckCircle2 className="h-4 w-4" />
                        <span>Application submitted</span>
                      </div>
                      <p className="mt-1 text-xs">
                        Submitted on {formatDate(existingApp.appliedAt)}
                      </p>
                      <div className="mt-3 flex items-center gap-2">
                        <span className="text-xs font-medium">Current Stage:</span>
                        <span
                          className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getStageBadge(
                            existingApp.status
                          )}`}
                        >
                          {formatCandidateStageLabel(existingApp.status)}
                        </span>
                      </div>
                    </div>
                    <Link
                      to="/candidate/applications"
                      className="flex w-full items-center justify-center rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700"
                    >
                      View My Applications
                    </Link>
                  </div>
                ) : isJobClosedOrUnavailable ? (
                  <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
                    <p className="font-semibold">
                      {isExpired ? 'Application Deadline Passed' : 'Applications Closed'}
                    </p>
                    <p className="mt-1 text-xs">
                      {isExpired
                        ? `This job opening closed on ${formatDate(job.applicationDeadline)}.`
                        : 'This job opening is no longer accepting applications.'}
                    </p>
                  </div>
                ) : (
                  <div className="mt-4 space-y-4">
                    <p className="text-sm text-slate-600">
                      Ready to apply? Continue to the dedicated application page to select or upload
                      your PDF resume and review before submitting.
                    </p>
                    <Link
                      to={`/jobs/${id}/apply`}
                      className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700"
                    >
                      <Send className="h-4 w-4" />
                      Apply Now
                    </Link>
                  </div>
                )}
              </div>
            </div>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
