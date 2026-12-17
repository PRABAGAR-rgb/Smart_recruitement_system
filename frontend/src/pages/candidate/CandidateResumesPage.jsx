import {
  AlertCircle,
  CheckCircle2,
  Download,
  Eye,
  FileText,
  Loader2,
  RefreshCw,
  Star,
  Trash2,
  Upload,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import ResumePreviewModal from '../../components/candidate/ResumePreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, formatFileSize } from '../../utils/formatters';

const MAX_PDF_BYTES = 5 * 1024 * 1024;

function getParseBadge(status) {
  switch (status) {
    case 'PARSED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'PARTIAL':
      return 'bg-amber-50 text-amber-800 border-amber-200';
    case 'FAILED':
      return 'bg-rose-50 text-rose-700 border-rose-200';
    default:
      return 'bg-slate-100 text-slate-600 border-slate-200';
  }
}

function validatePdfSelection(file) {
  if (!file) return 'Please select a PDF file.';
  const isPdfType = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf');
  if (!isPdfType) return 'Only PDF files (.pdf) are allowed.';
  if (file.size === 0) return 'Selected PDF file is empty.';
  if (file.size > MAX_PDF_BYTES) return 'Resume file size must not exceed 5 MB.';
  return null;
}

export default function CandidateResumesPage() {
  const [resumes, setResumes] = useState([]);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [busyResumeId, setBusyResumeId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [previewTarget, setPreviewTarget] = useState(null);

  const loadResumes = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listResumes();
      setResumes(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load your resumes.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadResumes();
  }, [loadResumes]);

  const handleUpload = async (e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    const validationErr = validatePdfSelection(file);
    if (validationErr) {
      setError(validationErr);
      setSuccess('');
      return;
    }

    setError('');
    setSuccess('');
    setUploading(true);
    try {
      await recruitmentApi.uploadResume(file, resumes.length === 0);
      await loadResumes();
      setSuccess('Resume uploaded and scanned cleanly.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to upload resume.').message);
    } finally {
      setUploading(false);
    }
  };

  const handleReplace = async (resumeId, e) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    const validationErr = validatePdfSelection(file);
    if (validationErr) {
      setError(validationErr);
      setSuccess('');
      return;
    }

    setError('');
    setSuccess('');
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.replaceResume(resumeId, file);
      await loadResumes();
      setSuccess('Resume replaced successfully.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to replace resume.').message);
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleReparse = async (resumeId) => {
    setError('');
    setSuccess('');
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.reparseResume(resumeId);
      await loadResumes();
      setSuccess('Resume details refreshed from PDF.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to re-scan resume.').message);
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleSetPrimary = async (resumeId) => {
    setError('');
    setSuccess('');
    setBusyResumeId(resumeId);
    try {
      await recruitmentApi.setPrimaryResume(resumeId);
      await loadResumes();
      setSuccess('Primary resume updated.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to set primary resume.').message);
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleDelete = async (resume) => {
    if (!window.confirm(`Delete "${resume.fileName}"? This cannot be undone.`)) {
      return;
    }
    setError('');
    setSuccess('');
    setBusyResumeId(resume.id);
    try {
      await recruitmentApi.deleteResume(resume.id);
      await loadResumes();
      setSuccess('Resume deleted.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to delete resume.').message);
    } finally {
      setBusyResumeId(null);
    }
  };

  const handleDownload = async (resume) => {
    try {
      await recruitmentApi.downloadResume(resume.id, resume.fileName);
    } catch (err) {
      setError(extractApiError(err, 'Unable to download resume.').message);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
            <div>
              <h1 className="text-2xl font-bold tracking-tight text-slate-900">My Resumes</h1>
              <p className="mt-1 text-sm text-slate-600">
                Upload, preview, replace, set primary, or remove your saved PDF resumes (max 5 MB).
              </p>
            </div>
            <label className="inline-flex cursor-pointer items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700">
              {uploading ? (
                <Loader2 className="h-4 w-4 animate-spin" />
              ) : (
                <Upload className="h-4 w-4" />
              )}
              <span>{uploading ? 'Uploading...' : 'Upload PDF Resume'}</span>
              <input
                type="file"
                accept="application/pdf,.pdf"
                onChange={handleUpload}
                disabled={uploading}
                className="hidden"
              />
            </label>
          </div>

          {error && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {success && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{success}</span>
            </div>
          )}

          <div className="mt-6 space-y-4">
            {loading ? (
              <div className="flex items-center justify-center py-12 text-sm text-slate-500">
                <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
                Loading your saved resumes...
              </div>
            ) : resumes.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50 px-4 py-12 text-center text-sm text-slate-500">
                <FileText className="mx-auto h-9 w-9 text-slate-300" />
                <p className="mt-2 font-medium text-slate-700">No resumes uploaded yet</p>
                <p className="mt-1 text-xs">
                  Upload a PDF resume so you can preview it and attach it when applying to jobs.
                </p>
              </div>
            ) : (
              resumes.map((resume) => {
                const isBusy = busyResumeId === resume.id;
                return (
                  <div key={resume.id} className="rounded-xl border border-slate-200 p-5">
                    <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
                      <div className="flex items-start gap-3">
                        <div className="rounded-lg bg-indigo-50 p-2.5 text-indigo-600">
                          <FileText className="h-5 w-5" />
                        </div>
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-slate-900">{resume.fileName}</span>
                            {resume.primary && (
                              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700">
                                <Star className="h-3 w-3" />
                                Primary
                              </span>
                            )}
                            <span
                              className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getParseBadge(
                                resume.parseStatus
                              )}`}
                            >
                              {resume.parseStatus || 'PENDING'}
                            </span>
                          </div>
                          <p className="mt-0.5 text-xs text-slate-500">
                            {formatFileSize(resume.fileSize)} • Uploaded{' '}
                            {formatDateTime(resume.uploadedAt)}
                          </p>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2">
                        <button
                          type="button"
                          onClick={() =>
                            setPreviewTarget({ id: resume.id, fileName: resume.fileName })
                          }
                          className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                        >
                          <Eye className="h-3.5 w-3.5" />
                          Preview
                        </button>
                        <button
                          type="button"
                          onClick={() => handleDownload(resume)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Download className="h-3.5 w-3.5" />
                          Download
                        </button>
                        <label className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50">
                          <Upload className="h-3.5 w-3.5" />
                          Replace
                          <input
                            type="file"
                            accept="application/pdf,.pdf"
                            onChange={(e) => handleReplace(resume.id, e)}
                            disabled={isBusy}
                            className="hidden"
                          />
                        </label>
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => handleReparse(resume.id)}
                          className="inline-flex items-center gap-1 rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                        >
                          <RefreshCw className={`h-3.5 w-3.5 ${isBusy ? 'animate-spin' : ''}`} />
                          Re-scan
                        </button>
                        {!resume.primary && (
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => handleSetPrimary(resume.id)}
                            className="rounded-lg border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
                          >
                            Set Primary
                          </button>
                        )}
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => handleDelete(resume)}
                          className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-3 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 disabled:opacity-50"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                          Delete
                        </button>
                      </div>
                    </div>

                    <div className="mt-3 rounded-xl bg-slate-50 p-3 text-xs text-slate-600">
                      {resume.parseMessage && (
                        <p className="font-medium text-slate-700">{resume.parseMessage}</p>
                      )}
                      <div className="mt-2 grid gap-2 sm:grid-cols-3">
                        <div>
                          <span className="font-semibold text-slate-700">Experience: </span>
                          {resume.detectedExperienceYears != null
                            ? `${resume.detectedExperienceYears} yrs`
                            : 'Not detected'}
                        </div>
                        <div>
                          <span className="font-semibold text-slate-700">Education: </span>
                          {resume.parsedEducation || 'Not detected'}
                        </div>
                        <div>
                          <span className="font-semibold text-slate-700">Certifications: </span>
                          {resume.parsedCertifications || 'Not detected'}
                        </div>
                      </div>
                      {resume.parsedSkills?.length > 0 && (
                        <div className="mt-2 flex flex-wrap gap-1.5">
                          {resume.parsedSkills.map((sk) => (
                            <span
                              key={sk}
                              className="rounded-md bg-white px-2 py-0.5 text-[11px] font-medium text-indigo-700 ring-1 ring-indigo-100"
                            >
                              {sk}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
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
