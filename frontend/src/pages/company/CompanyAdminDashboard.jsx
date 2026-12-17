import {
  AlertCircle,
  BarChart3,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  FileText,
  Loader2,
  Save,
  UserPlus,
  Users,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { governanceApi } from '../../api/governanceApi';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, getJobStatusBadge } from '../../utils/formatters';

const INITIAL_INVITE = {
  fullName: '',
  email: '',
  password: '',
  jobTitle: '',
  department: '',
  phone: '',
};

export default function CompanyAdminDashboard() {
  const [overview, setOverview] = useState(null);
  const [jobs, setJobs] = useState([]);
  const [profileForm, setProfileForm] = useState({
    name: '',
    industry: '',
    website: '',
    location: '',
    contactEmail: '',
    contactPhone: '',
    logoUrl: '',
    description: '',
  });
  const [inviteForm, setInviteForm] = useState(INITIAL_INVITE);
  const [jobRecruiterSelections, setJobRecruiterSelections] = useState({});

  const [loading, setLoading] = useState(true);
  const [savingProfile, setSavingProfile] = useState(false);
  const [inviting, setInviting] = useState(false);
  const [assigningJobId, setAssigningJobId] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [overviewRes, jobsRes] = await Promise.all([
        governanceApi.getCompanyAdminOverview(),
        recruitmentApi.listManagedJobs(),
      ]);
      const data = overviewRes?.data;
      setOverview(data || null);
      if (data?.company) {
        setProfileForm({
          name: data.company.name || '',
          industry: data.company.industry || '',
          website: data.company.website || '',
          location: data.company.location || '',
          contactEmail: data.company.contactEmail || '',
          contactPhone: data.company.contactPhone || '',
          logoUrl: data.company.logoUrl || '',
          description: data.company.description || '',
        });
      }
      setJobs(jobsRes?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load company administration dashboard.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setSavingProfile(true);
    try {
      await governanceApi.updateCompanyProfile(profileForm);
      setNotice('Company profile details updated.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update company profile.').message);
    } finally {
      setSavingProfile(false);
    }
  };

  const handleInviteRecruiter = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setInviting(true);
    try {
      const res = await governanceApi.inviteCompanyRecruiter(inviteForm);
      setNotice(`Recruiter account created for ${res?.data?.email || inviteForm.email}.`);
      setInviteForm(INITIAL_INVITE);
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to create company recruiter.').message);
    } finally {
      setInviting(false);
    }
  };

  const handleAssignRecruiter = async (jobId) => {
    const recruiterId = jobRecruiterSelections[jobId];
    if (!recruiterId) {
      setError('Select a recruiter from your company first.');
      return;
    }
    setError('');
    setNotice('');
    setAssigningJobId(jobId);
    try {
      await governanceApi.assignRecruiterToJob(jobId, Number(recruiterId));
      setNotice('Recruiter owner updated for vacancy.');
      await loadData();
    } catch (err) {
      setError(extractApiError(err, 'Unable to assign recruiter to job.').message);
    } finally {
      setAssigningJobId(null);
    }
  };

  const company = overview?.company;

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        {/* Hero */}
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-[#245B50] to-slate-900 p-8 text-white shadow-md">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold text-emerald-100">
              <Building2 className="h-3.5 w-3.5" />
              Company Admin — Tenant Workspace
            </span>
            {company && (
              <span className="rounded-full bg-white/10 px-3 py-1 text-xs font-semibold text-white">
                {company.approvalStatus} · {company.active ? 'Active' : 'Suspended'}
              </span>
            )}
          </div>
          <h1 className="mt-3 text-2xl font-bold tracking-tight sm:text-3xl">
            {company ? company.name : 'Company Administration'}
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-emerald-50/90">
            Manage your company profile, invite in-house HR recruiters, oversee vacancies and
            applicant pipelines, and track company recruitment performance.
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            <Link
              to="/company/jobs"
              className="inline-flex items-center gap-2 rounded-xl bg-white/15 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/25"
            >
              <Briefcase className="h-4 w-4" />
              Job Management
            </Link>
            <Link
              to="/company/jobs/new"
              className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2.5 text-sm font-semibold text-[#1B433B] transition hover:bg-emerald-50"
            >
              <FileText className="h-4 w-4" />
              + Create Job Opening
            </Link>
            <Link
              to="/manage/interviews"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Calendar className="h-4 w-4" />
              Interviews
            </Link>
            <Link
              to="/manage/offers"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <FileText className="h-4 w-4" />
              Offers
            </Link>
            <Link
              to="/manage/onboarding"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <ClipboardCheck className="h-4 w-4" />
              Onboarding
            </Link>
            <Link
              to="/manage/reports"
              className="inline-flex items-center gap-2 rounded-xl bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <BarChart3 className="h-4 w-4" />
              Company Reports
            </Link>
          </div>
        </div>

        {(error || notice) && (
          <div className="mt-6 space-y-2">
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
          <div className="mt-10 flex items-center gap-2 text-sm text-slate-500">
            <Loader2 className="h-5 w-5 animate-spin text-emerald-600" />
            <span>Loading company dashboard...</span>
          </div>
        ) : (
          <>
            {/* Company Metrics */}
            {overview && (
              <div className="mt-8 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Company Recruiters
                  </p>
                  <p className="mt-2 text-2xl font-bold text-slate-900">
                    {overview.totalRecruiters}
                  </p>
                  <p className="mt-1 text-xs text-slate-500">Scoped to {company?.name}</p>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Vacancies
                  </p>
                  <p className="mt-2 text-2xl font-bold text-slate-900">{overview.openJobs}</p>
                  <p className="mt-1 text-xs text-slate-500">
                    {overview.openJobs} open out of {overview.totalJobs} total
                  </p>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Company Applicants
                  </p>
                  <p className="mt-2 text-2xl font-bold text-slate-900">
                    {overview.totalApplications}
                  </p>
                  <p className="mt-1 text-xs text-slate-500">
                    {overview.hiredApplications} hired across your jobs
                  </p>
                </div>
                <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
                  <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                    Average Match Score
                  </p>
                  <p className="mt-2 text-2xl font-bold text-slate-900">
                    {overview.averageMatchPercentage ?? 0}%
                  </p>
                  <p className="mt-1 text-xs text-slate-500">Across company applications</p>
                </div>
              </div>
            )}

            {/* Company Profile & Recruiter Invite */}
            <div className="mt-8 grid gap-8 lg:grid-cols-12">
              {/* Update Own Company Profile */}
              <section className="lg:col-span-6">
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center gap-2 text-slate-900">
                    <Building2 className="h-5 w-5 text-[#245B50]" />
                    <h2 className="text-lg font-semibold">Company Profile</h2>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">
                    Only fields for your assigned company can be updated here.
                  </p>

                  <form onSubmit={handleSaveProfile} className="mt-5 space-y-3.5">
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Company Name *
                      </label>
                      <input
                        type="text"
                        required
                        value={profileForm.name}
                        onChange={(e) => setProfileForm((p) => ({ ...p, name: e.target.value }))}
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                    <div className="grid gap-3 sm:grid-cols-2">
                      <div>
                        <label className="block text-xs font-medium text-slate-700">Industry</label>
                        <input
                          type="text"
                          value={profileForm.industry}
                          onChange={(e) =>
                            setProfileForm((p) => ({ ...p, industry: e.target.value }))
                          }
                          className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-700">Location</label>
                        <input
                          type="text"
                          value={profileForm.location}
                          onChange={(e) =>
                            setProfileForm((p) => ({ ...p, location: e.target.value }))
                          }
                          className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                        />
                      </div>
                    </div>
                    <div className="grid gap-3 sm:grid-cols-2">
                      <div>
                        <label className="block text-xs font-medium text-slate-700">
                          Contact Email
                        </label>
                        <input
                          type="email"
                          value={profileForm.contactEmail}
                          onChange={(e) =>
                            setProfileForm((p) => ({ ...p, contactEmail: e.target.value }))
                          }
                          className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-medium text-slate-700">
                          Contact Phone
                        </label>
                        <input
                          type="text"
                          value={profileForm.contactPhone}
                          onChange={(e) =>
                            setProfileForm((p) => ({ ...p, contactPhone: e.target.value }))
                          }
                          className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                        />
                      </div>
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-700">Website</label>
                      <input
                        type="text"
                        value={profileForm.website}
                        onChange={(e) => setProfileForm((p) => ({ ...p, website: e.target.value }))}
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Description
                      </label>
                      <textarea
                        rows={3}
                        value={profileForm.description}
                        onChange={(e) =>
                          setProfileForm((p) => ({ ...p, description: e.target.value }))
                        }
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>

                    <button
                      type="submit"
                      disabled={savingProfile}
                      className="inline-flex items-center gap-2 rounded-xl bg-[#245B50] px-4 py-2.5 text-sm font-semibold text-white transition hover:brightness-110 disabled:opacity-60"
                    >
                      {savingProfile ? (
                        <Loader2 className="h-4 w-4 animate-spin" />
                      ) : (
                        <Save className="h-4 w-4" />
                      )}
                      Save Company Profile
                    </button>
                  </form>
                </div>
              </section>

              {/* Invite Recruiter & Team */}
              <section className="lg:col-span-6 space-y-6">
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center gap-2 text-slate-900">
                    <UserPlus className="h-5 w-5 text-[#245B50]" />
                    <h2 className="text-lg font-semibold">Add Company Recruiter</h2>
                  </div>
                  <p className="mt-1 text-xs text-slate-500">
                    Creates a Recruiter / HR account bound strictly to {company?.name}.
                  </p>

                  <form onSubmit={handleInviteRecruiter} className="mt-4 space-y-3">
                    <div className="grid gap-3 sm:grid-cols-2">
                      <input
                        type="text"
                        required
                        placeholder="Full Name *"
                        value={inviteForm.fullName}
                        onChange={(e) =>
                          setInviteForm((p) => ({ ...p, fullName: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                      <input
                        type="email"
                        required
                        placeholder="Work Email *"
                        value={inviteForm.email}
                        onChange={(e) => setInviteForm((p) => ({ ...p, email: e.target.value }))}
                        className="rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                    <div className="grid gap-3 sm:grid-cols-3">
                      <input
                        type="password"
                        required
                        minLength={8}
                        placeholder="Temp Password *"
                        value={inviteForm.password}
                        onChange={(e) =>
                          setInviteForm((p) => ({ ...p, password: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="Job Title"
                        value={inviteForm.jobTitle}
                        onChange={(e) =>
                          setInviteForm((p) => ({ ...p, jobTitle: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                      <input
                        type="text"
                        placeholder="Department"
                        value={inviteForm.department}
                        onChange={(e) =>
                          setInviteForm((p) => ({ ...p, department: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                    <button
                      type="submit"
                      disabled={inviting}
                      className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
                    >
                      {inviting && <Loader2 className="h-4 w-4 animate-spin" />}
                      Add Recruiter to Team
                    </button>
                  </form>
                </div>

                {/* Team Roster */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <div className="flex items-center gap-2 text-slate-900">
                    <Users className="h-5 w-5 text-[#245B50]" />
                    <h2 className="text-lg font-semibold">Recruiters in {company?.name}</h2>
                  </div>
                  {!overview?.recruiters?.length ? (
                    <p className="mt-3 text-sm text-slate-500">
                      No recruiters added yet. Add a recruiter above before posting jobs.
                    </p>
                  ) : (
                    <div className="mt-4 divide-y divide-slate-100">
                      {overview.recruiters.map((r) => (
                        <div
                          key={r.recruiterId}
                          className="flex items-center justify-between py-2.5 text-sm"
                        >
                          <div>
                            <div className="font-semibold text-slate-900">{r.fullName}</div>
                            <div className="text-xs text-slate-500">
                              {r.email}
                              {r.jobTitle ? ` · ${r.jobTitle}` : ''}
                            </div>
                          </div>
                          <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                            {r.assignedJobsCount} jobs
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </section>
            </div>

            {/* Company Vacancies & Recruiter Assignment */}
            <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-col justify-between gap-2 sm:flex-row sm:items-center">
                <div>
                  <h2 className="text-lg font-semibold text-slate-900">
                    Company Vacancies &amp; Recruiter Ownership
                  </h2>
                  <p className="text-xs text-slate-500">
                    Reassign any job within your company to an in-company recruiter, or review its
                    applicants.
                  </p>
                </div>
                <Link
                  to="/company/jobs"
                  className="text-xs font-semibold text-indigo-600 hover:text-indigo-700"
                >
                  Open Job Management →
                </Link>
              </div>

              {jobs.length === 0 ? (
                <p className="mt-5 text-sm text-slate-500">
                  No vacancies created for {company?.name} yet.{' '}
                  <Link to="/company/jobs/new" className="font-semibold text-indigo-600">
                    Create first job opening
                  </Link>
                  .
                </p>
              ) : (
                <div className="mt-5 overflow-x-auto">
                  <table className="w-full text-left text-sm">
                    <thead>
                      <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                        <th className="py-2.5 pr-3">Vacancy</th>
                        <th className="py-2.5 pr-3">Status</th>
                        <th className="py-2.5 pr-3">Current Recruiter</th>
                        <th className="py-2.5 pr-3">Reassign Owner</th>
                        <th className="py-2.5 text-right">Applicants</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {jobs.map((job) => (
                        <tr key={job.id}>
                          <td className="py-3 pr-3">
                            <div className="font-semibold text-slate-900">{job.title}</div>
                            <div className="text-xs text-slate-500">
                              {job.location} {job.department ? `· ${job.department}` : ''}
                            </div>
                          </td>
                          <td className="py-3 pr-3">
                            <span
                              className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getJobStatusBadge(
                                job.status
                              )}`}
                            >
                              {job.status}
                            </span>
                          </td>
                          <td className="py-3 pr-3 text-xs font-medium text-slate-700">
                            {job.recruiterName}
                          </td>
                          <td className="py-3 pr-3">
                            <div className="flex items-center gap-2">
                              <select
                                value={jobRecruiterSelections[job.id] ?? ''}
                                onChange={(e) =>
                                  setJobRecruiterSelections((prev) => ({
                                    ...prev,
                                    [job.id]: e.target.value,
                                  }))
                                }
                                className="rounded-lg border border-slate-300 bg-white px-2.5 py-1 text-xs"
                              >
                                <option value="">Select recruiter...</option>
                                {(overview?.recruiters || []).map((r) => (
                                  <option key={r.recruiterId} value={r.recruiterId}>
                                    {r.fullName}
                                  </option>
                                ))}
                              </select>
                              <button
                                type="button"
                                disabled={assigningJobId === job.id || !jobRecruiterSelections[job.id]}
                                onClick={() => handleAssignRecruiter(job.id)}
                                className="rounded-lg bg-slate-900 px-2.5 py-1 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50"
                              >
                                {assigningJobId === job.id ? '...' : 'Assign'}
                              </button>
                            </div>
                          </td>
                          <td className="py-3 text-right">
                            <Link
                              to={`/manage/jobs/${job.id}/applications`}
                              className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                            >
                              {job.applicationCount} Applicants
                            </Link>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Recent Company Activity */}
            {overview?.recentActivity?.length > 0 && (
              <section className="mt-8 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <h2 className="text-lg font-semibold text-slate-900">Recent Pipeline Activity</h2>
                <div className="mt-4 divide-y divide-slate-100">
                  {overview.recentActivity.map((item, idx) => (
                    <div
                      key={`${item.applicationId}-${idx}`}
                      className="flex flex-col justify-between gap-1 py-2.5 text-sm sm:flex-row sm:items-center"
                    >
                      <div>
                        <span className="font-semibold text-slate-800">{item.candidateName}</span>{' '}
                        <span className="text-slate-600">
                          on {item.jobTitle}: {item.fromStatus || 'NEW'} → {item.toStatus}
                        </span>
                      </div>
                      <span className="text-xs text-slate-500">
                        {formatDateTime(item.changedAt)}
                      </span>
                    </div>
                  ))}
                </div>
              </section>
            )}
          </>
        )}
      </main>

      <Footer />
    </div>
  );
}
