import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Edit3, Eye, Loader2, Send } from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import CompanyJobPreviewContent from '../../components/company/CompanyJobPreviewContent';
import { governanceApi } from '../../api/governanceApi';
import { extractApiError } from '../../utils/apiError';

export default function CompanyJobPreviewPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [job, setJob] = useState(null);
  const [loading, setLoading] = useState(true);
  const [publishing, setPublishing] = useState(false);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const loadPreview = async () => {
      setLoading(true);
      setError('');
      try {
        const res = await governanceApi.previewCompanyJob(id);
        if (active) setJob(res?.data || null);
      } catch (err) {
        if (active) setError(extractApiError(err, 'Unable to load job preview.').message);
      } finally {
        if (active) setLoading(false);
      }
    };
    loadPreview();
    return () => {
      active = false;
    };
  }, [id]);

  const handlePublish = async () => {
    setError('');
    setPublishing(true);
    try {
      await governanceApi.publishCompanyJob(id);
      setConfirmOpen(false);
      navigate(`/company/jobs/${id}`, { replace: true });
    } catch (err) {
      setError(extractApiError(err, 'Unable to publish job opening.').message);
      setConfirmOpen(false);
    } finally {
      setPublishing(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-8 sm:px-6 lg:px-8">
        <div className="mb-6 flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-indigo-200 bg-indigo-50 px-5 py-3.5">
          <div className="flex items-center gap-2 text-sm font-medium text-indigo-900">
            <Eye className="h-4 w-4 text-indigo-600" />
            <span>
              Candidate-Facing Preview Mode — This is how candidates will see this job once
              published.
            </span>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <Link
              to={`/company/jobs/${id}`}
              className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Admin View
            </Link>
            {job && job.status !== 'ARCHIVED' && (
              <Link
                to={`/company/jobs/${id}/edit`}
                className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                <Edit3 className="h-3.5 w-3.5" />
                Edit Details
              </Link>
            )}
            {job?.status === 'DRAFT' && (
              <button
                type="button"
                disabled={publishing}
                onClick={() => setConfirmOpen(true)}
                className="inline-flex items-center gap-1.5 rounded-xl bg-[#245B50] px-4 py-1.5 text-xs font-semibold text-white hover:bg-[#1b463d]"
              >
                <Send className="h-3.5 w-3.5" />
                Publish Now
              </button>
            )}
          </div>
        </div>

        {error && (
          <div className="mb-6 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {loading ? (
          <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white p-10 text-sm text-slate-500">
            <Loader2 className="h-5 w-5 animate-spin text-[#245B50]" />
            <span>Rendering preview...</span>
          </div>
        ) : job ? (
          <CompanyJobPreviewContent job={job} showStatusBadge showInternalDetails={false} />
        ) : null}

        {confirmOpen && job && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
            <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
              <h3 className="text-lg font-bold text-slate-900">Publish Job Opening?</h3>
              <p className="mt-2 text-sm text-slate-600">
                Publishing <strong>{job.title}</strong> makes it immediately visible to candidates
                searching for jobs.
              </p>
              <div className="mt-5 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmOpen(false)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  disabled={publishing}
                  onClick={handlePublish}
                  className="inline-flex items-center gap-2 rounded-xl bg-[#245B50] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1b463d]"
                >
                  {publishing && <Loader2 className="h-4 w-4 animate-spin" />}
                  Confirm & Publish
                </button>
              </div>
            </div>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
