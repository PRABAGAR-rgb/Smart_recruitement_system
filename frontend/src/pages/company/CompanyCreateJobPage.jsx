import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Loader2 } from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import CompanyJobForm from '../../components/company/CompanyJobForm';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';

export default function CompanyCreateJobPage() {
  const navigate = useNavigate();
  const [companyName, setCompanyName] = useState('');
  const [recruiters, setRecruiters] = useState([]);
  const [interviewers, setInterviewers] = useState([]);
  const [loadingContext, setLoadingContext] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const loadContext = async () => {
      setLoadingContext(true);
      try {
        const [profileRes, recRes, intRes] = await Promise.all([
          governanceApi.getCompanyProfile(),
          governanceApi.listCompanyRecruiters(),
          recruitmentApi.listSelectableInterviewers(),
        ]);
        if (!active) return;
        setCompanyName(profileRes?.data?.name || '');
        setRecruiters(recRes?.data || []);
        setInterviewers(intRes?.data || []);
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load company job form context.').message);
        }
      } finally {
        if (active) setLoadingContext(false);
      }
    };
    loadContext();
    return () => {
      active = false;
    };
  }, []);

  const handleCreate = async (payload, intent) => {
    setError('');
    setSubmitting(true);
    try {
      const res = await governanceApi.createCompanyJob(payload);
      const created = res?.data;
      if (intent === 'preview' && created?.id) {
        navigate(`/company/jobs/${created.id}/preview`, { replace: true });
      } else if (created?.id) {
        navigate(`/company/jobs/${created.id}`, { replace: true });
      } else {
        navigate('/company/jobs', { replace: true });
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to create job opening.').message);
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
            to="/company/jobs"
            className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-[#245B50]"
          >
            <ArrowLeft className="h-4 w-4" />
            Back to Job Management
          </Link>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
            Create Job Opening
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Fill out the complete job specification, compensation, location, and hiring team for{' '}
            <strong>{companyName || 'your company'}</strong>.
          </p>
        </div>

        {loadingContext ? (
          <div className="flex items-center gap-2 rounded-2xl border border-slate-200 bg-white p-8 text-sm text-slate-500">
            <Loader2 className="h-5 w-5 animate-spin text-[#245B50]" />
            <span>Loading company profile and recruitment team...</span>
          </div>
        ) : (
          <CompanyJobForm
            mode="create"
            companyName={companyName}
            recruiters={recruiters}
            interviewers={interviewers}
            submitting={submitting}
            serverError={error}
            onSubmit={handleCreate}
            onCancel={() => navigate('/company/jobs')}
          />
        )}
      </main>

      <Footer />
    </div>
  );
}
