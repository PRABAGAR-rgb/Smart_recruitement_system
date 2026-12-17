import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Building2,
  Calendar,
  CheckCircle2,
  Eye,
  FileText,
  Loader2,
  MapPin,
  RefreshCw,
  Send,
  Upload,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import ResumePreviewModal from '../../components/candidate/ResumePreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatCandidateStageLabel,
  formatDate,
  formatDateTime,
  formatEnumLabel,
  formatFileSize,
  getStageBadge,
} from '../../utils/formatters';

const MAX_PDF_BYTES = 5 * 1024 * 1024;

function validatePdfFile(file) {
  if (!file) return 'Please select a PDF file.';
  const isPdf = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
  if (!isPdf) return 'Only PDF (.pdf) resume files are allowed.';
  if (file.size === 0) return 'Selected PDF file is empty.';
  if (file.size > MAX_PDF_BYTES) return 'Resume file size must not exceed 5 MB.';
  return null;
}

export default function CandidateJobApplyPage() {
  const { id } = useParams();
  const navigate = useNavigate();

  const [job, setJob] = useState(null);
  const [resumes, setResumes] = useState([]);
  const [selectedResumeId, setSelectedResumeId] = useState('');
  const [existingApp, setExistingApp] = useState(null);
  const [submittedApp, setSubmittedApp] = useState(null);

  const [reviewStep, setReviewStep] = useState(false);
  const [loading, setLoading] = useState(true);
  const [uploadingResume, setUploadingResume] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [duplicateDetected, setDuplicateDetected] = useState(false);
  const [previewTarget, setPreviewTarget] = useState(null);

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const [jobRes, resumesRes, appsRes] = await Promise.all([
          recruitmentApi.getPublishedJob(id),
          recruitmentApi.listResumes(),
          recruitmentApi.listCandidateApplications(),
        ]);
        if (!active) return;
        setJob(jobRes?.data || null);
        const list = resumesRes?.data || [];
        setResumes(list);
        const primary = list.find((r) => r.primary) || list[0];
        if (primary) setSelectedResumeId(String(primary.id));

        const already = (appsRes?.data || []).find((a) => String(a.jobId) === String(id));
        setExistingApp(already || null);
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load job application details.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [id]);

  const handleUploadNew = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    const clientErr = validatePdfFile(file);
    if (clientErr) {
      setError(clientErr);
      return;
    }
    setError('');
    setUploadingResume(true);
    try {
      const res = await recruitmentApi.uploadResume(file, resumes.length === 0);
      const uploaded = res?.data;
      if (uploaded) {
        setResumes((prev) => [uploaded, ...prev]);
        setSelectedResumeId(String(uploaded.id));
      }
    } catch (err) {
      setError(extractApiError(err, 'Resume upload failed.').message);
    } finally {
      setUploadingResume(false);
    }
  };

  const handleReplaceSelected = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!selectedResumeId) return;
    const clientErr = validatePdfFile(file);
    if (clientErr) {
      setError(clientErr);
      return;
    }
    setError('');
    setUploadingResume(true);
    try {
      const res = await recruitmentApi.replaceResume(Number(selectedResumeId), file);
      const replaced = res?.data;
      if (replaced) {
        setResumes((prev) => prev.map((r) => (r.id === replaced.id ? replaced : r)));
        setSelectedResumeId(String(replaced.id));
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to replace resume.').message);
    } finally {
      setUploadingResume(false);
    }
  };

  const handleProceedToReview = () => {
    setError('');
    if (!selectedResumeId) {
      setError('Please select or upload a PDF resume before continuing.');
      return;
    }
    setReviewStep(true);
  };

  const handleSubmitApplication = async () => {
    setError('');
    setDuplicateDetected(false);
    if (!selectedResumeId) {
      setError('A PDF resume is required to submit this application.');
      setReviewStep(false);
      return;
    }
    setSubmitting(true);
    try {
      const res = await recruitmentApi.applyToJob({
        jobId: Number(id),
        resumeId: Number(selectedResumeId),
      });
      setSubmittedApp(res?.data || null);
    } catch (err) {
      if (err?.response?.status === 409) {
        setDuplicateDetected(true);
      }
      setError(extractApiError(err, 'Unable to submit application.').message);
    } finally {
      setSubmitting(false);
    }
  };

  const selectedResume = resumes.find((r) => String(r.id) === String(selectedResumeId)) || null;
  const todayIso = new Date().toISOString().slice(0, 10);
  const isExpired = Boolean(job?.applicationDeadline && job.applicationDeadline < todayIso);
  const isUnavailable = Boolean(job && (job.status !== 'OPEN' || isExpired));

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-4xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to={`/jobs/${id}`}
            className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 transition hover:text-indigo-600"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to job details
          </Link>
          <Link
            to="/jobs"
            className="text-xs font-semibold text-slate-500 hover:text-indigo-600"
          >
            All Open Jobs
          </Link>
        </div>

        {loading ? (
          <div className="mt-6 flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading application workspace...
          </div>
        ) : !job ? (
          <div className="mt-6 rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">
            <div className="flex items-center gap-2 font-semibold">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error || 'This job opening could not be found or is no longer available.'}</span>
            </div>
            <Link
              to="/jobs"
              className="mt-4 inline-block rounded-xl bg-slate-900 px-4 py-2 text-xs font-semibold text-white"
            >
              Browse Open Jobs
            </Link>
          </div>
        ) : (
          <div className="mt-6 space-y-6">
            {/* Vacancy Confirmation Header */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <span className="inline-block rounded-full bg-indigo-50 px-3 py-0.5 text-xs font-semibold text-indigo-700">
                    Applying For Vacancy
                  </span>
                  <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
                    {job.title}
                  </h1>
                  <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-slate-600">
                    <span className="inline-flex items-center gap-1.5 font-medium text-slate-800">
                      <Building2 className="h-4 w-4 text-indigo-600" />
                      {job.company?.name}
                    </span>
                    <span className="inline-flex items-center gap-1">
                      <MapPin className="h-4 w-4 text-slate-400" />
                      {job.location}
                    </span>
                    <span>{formatEnumLabel(job.workMode)}</span>
                    <span>{formatEnumLabel(job.employmentType)}</span>
                    {job.applicationDeadline && (
                      <span className="inline-flex items-center gap-1 text-amber-700">
                        <Calendar className="h-3.5 w-3.5" />
                        Closes {formatDate(job.applicationDeadline)}
                      </span>
                    )}
                  </div>
                </div>
              </div>
              <p className="mt-4 line-clamp-3 border-t border-slate-100 pt-4 text-sm leading-relaxed text-slate-600">
                {job.description}
              </p>
            </section>

            {/* Confirmation / Duplicate / Unavailable / Form */}
            {submittedApp ? (
              <section className="rounded-2xl border border-emerald-200 bg-white p-8 shadow-sm">
                <div className="flex items-start gap-3">
                  <div className="rounded-full bg-emerald-100 p-2 text-emerald-700">
                    <CheckCircle2 className="h-6 w-6" />
                  </div>
                  <div>
                    <h2 className="text-xl font-bold text-slate-900">Application Submitted</h2>
                    <p className="mt-1 text-sm text-slate-600">
                      Your resume-only application for{' '}
                      <span className="font-semibold text-slate-900">{submittedApp.jobTitle}</span>{' '}
                      has been routed to the hiring team.
                    </p>
                  </div>
                </div>

                <div className="mt-6 grid gap-4 rounded-xl bg-slate-50 p-4 text-sm sm:grid-cols-3">
                  <div>
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Job Title
                    </p>
                    <p className="mt-1 font-semibold text-slate-900">{submittedApp.jobTitle}</p>
                  </div>
                  <div>
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Submission Date
                    </p>
                    <p className="mt-1 font-semibold text-slate-900">
                      {formatDateTime(submittedApp.appliedAt)}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Status
                    </p>
                    <span
                      className={`mt-1 inline-block rounded-full border px-3 py-0.5 text-xs font-semibold ${getStageBadge(
                        submittedApp.status
                      )}`}
                    >
                      {formatCandidateStageLabel(submittedApp.status)}
                    </span>
                  </div>
                </div>

                <div className="mt-6 flex flex-wrap gap-3">
                  <Link
                    to="/candidate/applications"
                    className="rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
                  >
                    Go to My Applications
                  </Link>
                  <Link
                    to="/jobs"
                    className="rounded-xl border border-slate-300 px-5 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Browse More Jobs
                  </Link>
                </div>
              </section>
            ) : existingApp ? (
              <section className="rounded-2xl border border-amber-200 bg-white p-8 shadow-sm">
                <h2 className="text-lg font-bold text-slate-900">Already Applied</h2>
                <p className="mt-1 text-sm text-slate-600">
                  You already submitted an application for{' '}
                  <span className="font-semibold text-slate-900">{job.title}</span> on{' '}
                  {formatDate(existingApp.appliedAt)}. Duplicate applications are not allowed.
                </p>
                <div className="mt-4 flex items-center gap-2 text-xs">
                  <span className="font-medium text-slate-500">Current Status:</span>
                  <span
                    className={`rounded-full border px-2.5 py-0.5 font-semibold ${getStageBadge(
                      existingApp.status
                    )}`}
                  >
                    {formatCandidateStageLabel(existingApp.status)}
                  </span>
                </div>
                <div className="mt-6 flex gap-3">
                  <Link
                    to="/candidate/applications"
                    className="rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
                  >
                    View My Applications
                  </Link>
                  <Link
                    to="/jobs"
                    className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                  >
                    Back to Jobs
                  </Link>
                </div>
              </section>
            ) : isUnavailable ? (
              <section className="rounded-2xl border border-amber-200 bg-amber-50 p-6 text-sm text-amber-900">
                <p className="font-semibold">
                  {isExpired ? 'Application Deadline Passed' : 'Applications Closed'}
                </p>
                <p className="mt-1 text-xs">
                  {isExpired
                    ? `This job opening closed on ${formatDate(job.applicationDeadline)} and is no longer accepting applications.`
                    : 'This job opening is currently closed or unavailable.'}
                </p>
              </section>
            ) : (
              <section className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
                {/* Step Indicator */}
                <div className="mb-6 flex items-center gap-4 border-b border-slate-100 pb-4 text-xs font-semibold">
                  <span className={!reviewStep ? 'text-indigo-600' : 'text-emerald-600'}>
                    1. Select or Upload Resume
                  </span>
                  <span className="text-slate-300">/</span>
                  <span className={reviewStep ? 'text-indigo-600' : 'text-slate-400'}>
                    2. Final Review &amp; Submit
                  </span>
                </div>

                {error && (
                  <div className="mb-5 space-y-1.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-xs text-rose-700">
                    <div className="flex items-start gap-2">
                      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                      <span>{error}</span>
                    </div>
                    {duplicateDetected && (
                      <Link
                        to="/candidate/applications"
                        className="inline-block font-semibold underline"
                      >
                        View your existing application in My Applications &rarr;
                      </Link>
                    )}
                  </div>
                )}

                {!reviewStep ? (
                  <div className="space-y-5">
                    <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                      <div>
                        <h2 className="text-lg font-bold text-slate-900">
                          Attach One Resume (PDF)
                        </h2>
                        <p className="text-xs text-slate-500">
                          Resume-only application — select an existing PDF or upload a new one (max 5
                          MB). No cover letter or extra documents required.
                        </p>
                      </div>
                      <label className="inline-flex cursor-pointer items-center gap-1.5 self-start rounded-xl border border-indigo-200 bg-indigo-50 px-3.5 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100">
                        {uploadingResume ? (
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                        ) : (
                          <Upload className="h-3.5 w-3.5" />
                        )}
                        <span>{uploadingResume ? 'Uploading...' : 'Upload New PDF'}</span>
                        <input
                          type="file"
                          accept="application/pdf,.pdf"
                          onChange={handleUploadNew}
                          disabled={uploadingResume}
                          className="hidden"
                        />
                      </label>
                    </div>

                    {resumes.length > 0 ? (
                      <div className="space-y-3">
                        <label className="block text-xs font-semibold uppercase tracking-wide text-slate-500">
                          Saved Resumes
                        </label>
                        <select
                          value={selectedResumeId}
                          onChange={(e) => setSelectedResumeId(e.target.value)}
                          className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                        >
                          {resumes.map((r) => (
                            <option key={r.id} value={r.id}>
                              {r.fileName} ({formatFileSize(r.fileSize)})
                              {r.primary ? ' — Primary' : ''}
                            </option>
                          ))}
                        </select>

                        {selectedResume && (
                          <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                            <div className="flex items-center gap-3 min-w-0">
                              <div className="rounded-lg bg-indigo-100 p-2 text-indigo-700">
                                <FileText className="h-5 w-5" />
                              </div>
                              <div className="min-w-0">
                                <p className="truncate text-sm font-semibold text-slate-900">
                                  {selectedResume.fileName}
                                </p>
                                <p className="text-xs text-slate-500">
                                  {formatFileSize(selectedResume.fileSize)}
                                  {selectedResume.primary ? ' • Primary resume' : ''}
                                </p>
                              </div>
                            </div>
                            <div className="flex items-center gap-2">
                              <button
                                type="button"
                                onClick={() =>
                                  setPreviewTarget({
                                    id: selectedResume.id,
                                    fileName: selectedResume.fileName,
                                  })
                                }
                                className="inline-flex items-center gap-1 rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
                              >
                                <Eye className="h-3.5 w-3.5" />
                                Preview
                              </button>
                              <label className="inline-flex cursor-pointer items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100">
                                <RefreshCw className="h-3.5 w-3.5" />
                                Replace PDF
                                <input
                                  type="file"
                                  accept="application/pdf,.pdf"
                                  onChange={handleReplaceSelected}
                                  disabled={uploadingResume}
                                  className="hidden"
                                />
                              </label>
                            </div>
                          </div>
                        )}
                      </div>
                    ) : (
                      <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 px-4 py-8 text-center text-xs text-slate-500">
                        <FileText className="mx-auto h-8 w-8 text-slate-300" />
                        <p className="mt-2 font-medium text-slate-700">No saved PDF resume yet</p>
                        <p className="mt-1">
                          Upload a PDF above, or manage your resume in{' '}
                          <Link
                            to="/candidate/profile#resume"
                            className="font-semibold text-indigo-600 underline"
                          >
                            Candidate Profile
                          </Link>{' '}
                          before applying (PDF only, max 5 MB).
                        </p>
                      </div>
                    )}

                    <div className="flex flex-wrap items-center justify-end gap-3 border-t border-slate-100 pt-5">
                      <button
                        type="button"
                        onClick={() => navigate(`/jobs/${id}`)}
                        className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        Cancel
                      </button>
                      <button
                        type="button"
                        disabled={!selectedResumeId || uploadingResume}
                        onClick={handleProceedToReview}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                      >
                        Review Application
                        <ArrowRight className="h-4 w-4" />
                      </button>
                    </div>
                  </div>
                ) : (
                  <div className="space-y-5">
                    <div>
                      <h2 className="text-lg font-bold text-slate-900">Final Review</h2>
                      <p className="text-xs text-slate-500">
                        Confirm your vacancy and attached resume before submitting.
                      </p>
                    </div>

                    <div className="grid gap-4 rounded-xl border border-slate-200 bg-slate-50 p-5 text-sm sm:grid-cols-2">
                      <div>
                        <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                          Vacancy
                        </p>
                        <p className="mt-1 font-semibold text-slate-900">{job.title}</p>
                        <p className="text-xs text-slate-600">
                          {job.company?.name} • {job.location}
                        </p>
                      </div>
                      <div>
                        <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                          Selected Resume
                        </p>
                        <p className="mt-1 font-semibold text-slate-900">
                          {selectedResume?.fileName}
                        </p>
                        <p className="text-xs text-slate-600">
                          {formatFileSize(selectedResume?.fileSize)} • PDF Only
                        </p>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-5">
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => setReviewStep(false)}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                      >
                        <ArrowLeft className="h-4 w-4" />
                        Change Resume
                      </button>
                      <div className="flex items-center gap-3">
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() => navigate(`/jobs/${id}`)}
                          className="rounded-xl border border-slate-300 px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={handleSubmitApplication}
                          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                        >
                          {submitting ? (
                            <Loader2 className="h-4 w-4 animate-spin" />
                          ) : (
                            <Send className="h-4 w-4" />
                          )}
                          {submitting ? 'Submitting...' : 'Submit Application'}
                        </button>
                      </div>
                    </div>
                  </div>
                )}
              </section>
            )}
          </div>
        )}
      </main>

      {previewTarget && (
        <ResumePreviewModal
          resumeId={previewTarget.id}
          fileName={previewTarget.fileName}
          onClose={() => setPreviewTarget(null)}
        />
      )}

      <Footer />
    </div>
  );
}
