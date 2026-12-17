import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { AlertCircle, ArrowLeft, Loader2 } from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import CompanyJobForm from '../../components/company/CompanyJobForm';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';

export default function CompanyEditJobPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [job, setJob] = useState(null);
  const [recruiters, setRecruiters] = useState([]);
  const [interviewers, setInterviewers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [submitError, setSubmitError] = useState('');

  useEffect(() => {
    let active = true;
    const loadData = async () => {
      setLoading(true);
      setLoadError('');
      try {
        const [jobRes, recRes, intRes] = await Promise.all([
          governanceApi.getCompanyJobDetails(id),
          governanceApi.listCompanyRecruiters(),
          recruitmentApi.listSelectableInterviewers(),
        ]);
        if (!active) return;
        setJob(jobRes?.data || null);
        setRecruiters(recRes?.data || []);
        setInterviewers(intRes?.data || []);
      } catch (err) {
        if (active) {
          setLoadError(extractApiError(err, 'Unable to load job details for editing.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    };
    loadData();
    return () => {
      active = false;
    };
  }, [id]);

  const handleUpdate = async (payload, intent) => {
    setSubmitError('');
    setSubmitting(true);
    try {
      await governanceApi.updateCompanyJob(id, payload);
      if (intent === 'preview') {
        navigate(`/company/jobs/${id}/preview`, { replace: true });
      } else {
        navigate(`/company/jobs/${id}`, { replace: true });
      }
    } catch (err) {
      setSubmitError(extractApiError(err, 'Unable to update job opening.').message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6 lg:px-8">
        <div className="mb-6">
          <Link
            to={`/company/jobs/${id}`}
            className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-[#245B50]"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to Job Details
          </Link>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
            Edit Job Opening
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Update job specifications, compensation, skills, or hiring team assignments.
          </p>
        </div>

        {loading ? (
          <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white p-8 text-sm text-slate-500">
            <Loader2 className="h-5 w-5 animate-spin text-[#245B50]" />
            <span>Loading job opening...</span>
          </div>
        ) : loadError || !job ? (
          <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
            <AlertCircle className="h-5 w-5 shrink-0" />
            <span>{loadError || 'Job opening not found.'}</span>
          </div>
        ) : (
          <CompanyJobForm
            mode="edit"
            companyName={job.company?.name || ''}
            initialJob={job}
            recruiters={recruiters}
            interviewers={interviewers}
            submitting={submitting}
            serverError={submitError}
            onSubmit={handleUpdate}
            onCancel={() => navigate(`/company/jobs/${id}`)}
          />
        )}
      </main>

      <Footer />
    </div>
  );
}
