import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Edit3,
  Eye,
  Loader2,
  PauseCircle,
  PlayCircle,
  Send,
  Trash2,
  Users,
  XCircle,
} from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import CompanyJobPreviewContent from '../../components/company/CompanyJobPreviewContent';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';

export default function CompanyJobDetailPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [job, setJob] = useState(null);
  const [appCountInfo, setAppCountInfo] = useState(null);
  const [recruiters, setRecruiters] = useState([]);
  const [interviewers, setInterviewers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [confirmType, setConfirmType] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [jobRes, countRes, recRes, intRes] = await Promise.all([
        governanceApi.getCompanyJobDetails(id),
        governanceApi.getCompanyJobApplicationCount(id),
        governanceApi.listCompanyRecruiters(),
        recruitmentApi.listSelectableInterviewers(),
      ]);
      setJob(jobRes?.data || null);
      setAppCountInfo(countRes?.data || null);
      setRecruiters(recRes?.data || []);
      setInterviewers(intRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load job details.').message);
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleWorkflowAction = async (type) => {
    setError('');
    setNotice('');
    setBusy(true);
    try {
      if (type === 'publish') {
        const res = await governanceApi.publishCompanyJob(id);
        setJob(res?.data || null);
        setNotice('Job opening published! Candidates can now discover and apply to this role.');
      } else if (type === 'pause') {
        const res = await governanceApi.pauseCompanyJob(id);
        setJob(res?.data || null);
        setNotice('Hiring paused. This job is temporarily hidden from Candidate Job Search.');
      } else if (type === 'reopen') {
        const res = await governanceApi.reopenCompanyJob(id);
        setJob(res?.data || null);
        setNotice('Job opening reopened and visible to candidates.');
      } else if (type === 'close') {
        const res = await governanceApi.closeCompanyJob(id);
        setJob(res?.data || null);
        setNotice('Job opening closed.');
      } else if (type === 'delete') {
        await governanceApi.deleteCompanyDraftJob(id);
        navigate('/company/jobs', { replace: true });
        return;
      }
      setConfirmType(null);
      const countRes = await governanceApi.getCompanyJobApplicationCount(id);
      setAppCountInfo(countRes?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Action could not be completed.').message);
      setConfirmType(null);
    } finally {
      setBusy(false);
    }
  };

  const countValue = appCountInfo?.applicationCount ?? job?.applicationCount ?? 0;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6 lg:px-8">
        <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
          <Link
            to="/company/jobs"
            className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-[#245B50]"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to Job Management
          </Link>

          {job && (
            <div className="flex flex-wrap items-center gap-2">
              <Link
                to={`/manage/jobs/${job.id}/applications`}
                className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-3.5 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
              >
                <Users className="h-4 w-4" />
                Applications ({countValue})
              </Link>
              <Link
                to={`/company/jobs/${job.id}/preview`}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                <Eye className="h-4 w-4" />
                Preview Candidate View
              </Link>
              {job.status !== 'ARCHIVED' && (
                <Link
                  to={`/company/jobs/${job.id}/edit`}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <Edit3 className="h-4 w-4" />
                  Edit Job
                </Link>
              )}
              {job.status === 'DRAFT' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => setConfirmType('publish')}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-[#245B50] px-4 py-2 text-xs font-semibold text-white hover:bg-[#1b463d]"
                >
                  <Send className="h-4 w-4" />
                  Publish Job
                </button>
              )}
              {job.status === 'OPEN' && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => handleWorkflowAction('pause')}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-orange-200 bg-orange-50 px-3.5 py-2 text-xs font-semibold text-orange-700 hover:bg-orange-100"
                >
                  <PauseCircle className="h-4 w-4" />
                  Pause Hiring
                </button>
              )}
              {(job.status === 'PAUSED' || job.status === 'CLOSED') && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => handleWorkflowAction('reopen')}
                  className="inline-flex items-center gap-1.5 rounded-xl bg-[#245B50] px-3.5 py-2 text-xs font-semibold text-white hover:bg-[#1b463d]"
                >
                  <PlayCircle className="h-4 w-4" />
                  Reopen Job
                </button>
              )}
              {(job.status === 'OPEN' || job.status === 'PAUSED' || job.status === 'DRAFT') && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => setConfirmType('close')}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                >
                  <XCircle className="h-4 w-4" />
                  Close Job
                </button>
              )}
              {job.status === 'DRAFT' && countValue === 0 && (
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => setConfirmType('delete')}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-2 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                >
                  <Trash2 className="h-4 w-4" />
                  Delete Draft
                </button>
              )}
            </div>
          )}
        </div>

        {(error || notice) && (
          <div className="mb-6 space-y-2">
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
          <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white p-10 text-sm text-slate-500">
            <Loader2 className="h-5 w-5 animate-spin text-[#245B50]" />
            <span>Loading job specification...</span>
          </div>
        ) : job ? (
          <CompanyJobPreviewContent
            job={job}
            showStatusBadge
            showInternalDetails
            recruiters={recruiters}
            interviewers={interviewers}
          />
        ) : null}

        {confirmType && job && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
            <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
              <h3 className="text-lg font-bold text-slate-900">
                {confirmType === 'publish' && 'Publish Job Opening?'}
                {confirmType === 'close' && 'Close Job Opening?'}
                {confirmType === 'delete' && 'Delete Draft Job?'}
              </h3>
              <p className="mt-2 text-sm text-slate-600">
                {confirmType === 'publish' &&
                  `Publishing "${job.title}" makes it visible on Candidate Job Search immediately.`}
                {confirmType === 'close' &&
                  `Closing "${job.title}" prevents new applications and removes it from active candidate search.`}
                {confirmType === 'delete' &&
                  `Permanently delete draft "${job.title}"? This action cannot be undone.`}
              </p>
              <div className="mt-5 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmType(null)}
                  className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => handleWorkflowAction(confirmType)}
                  className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold text-white ${
                    confirmType === 'delete'
                      ? 'bg-rose-600 hover:bg-rose-700'
                      : confirmType === 'publish'
                        ? 'bg-[#245B50] hover:bg-[#1b463d]'
                        : 'bg-slate-800 hover:bg-slate-900'
                  }`}
                >
                  {busy && <Loader2 className="h-4 w-4 animate-spin" />}
                  Confirm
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
