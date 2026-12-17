import {
  AlertCircle,
  BarChart3,
  Briefcase,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  Eye,
  FileSearch,
  Loader2,
  Search,
  Settings,
  Shield,
  UserCog,
  UserPlus,
  Users,
  X,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { profileApi } from '../../api/profileApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime } from '../../utils/formatters';

const INITIAL_FORM = {
  fullName: '',
  email: '',
  password: '',
  role: 'RECRUITER',
  companyId: '',
  companyName: '',
  companyIndustry: '',
  companyLocation: '',
  jobTitle: '',
  department: '',
};

export default function AdminDashboard() {
  const { user: currentUser } = useAuth();
  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 1,
  });
  const [companies, setCompanies] = useState([]);
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [form, setForm] = useState(INITIAL_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const [detailUser, setDetailUser] = useState(null);
  const [roleModalUser, setRoleModalUser] = useState(null);
  const [roleForm, setRoleForm] = useState({
    role: 'RECRUITER',
    companyId: '',
    companyName: '',
    jobTitle: '',
    department: '',
  });
  const [savingRole, setSavingRole] = useState(false);
  const [confirmRoleChange, setConfirmRoleChange] = useState(false);
  const [statusConfirmUser, setStatusConfirmUser] = useState(null);
  const [updatingStatus, setUpdatingStatus] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const [usersRes, companiesRes] = await Promise.all([
        profileApi.searchUsers({
          role: roleFilter || undefined,
          active: statusFilter === '' ? undefined : statusFilter === 'true',
          q: search.trim() || undefined,
          page,
          size: 10,
        }),
        profileApi.listCompanies(),
      ]);
      if (usersRes?.data) setPageData(usersRes.data);
      setCompanies(companiesRes?.data || []);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load admin data.');
      setError(typeof parsed === 'string' ? parsed : parsed.message);
    } finally {
      setLoading(false);
    }
  }, [roleFilter, statusFilter, search, page]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const handleCreateUser = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (!form.fullName.trim() || !form.email.trim() || form.password.length < 8) {
      setError('Full name, valid email, and password (min 8 chars) are required.');
      return;
    }

    const requiresCompany = form.role === 'RECRUITER' || form.role === 'COMPANY_ADMIN';
    if (requiresCompany && !form.companyId && !form.companyName.trim()) {
      setError('Recruiter and Company Admin accounts require selecting an existing company or entering a new company name.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
        role: form.role,
        companyId: requiresCompany && form.companyId ? Number(form.companyId) : null,
        companyName:
          requiresCompany && !form.companyId ? form.companyName.trim() : null,
        companyIndustry:
          requiresCompany && !form.companyId ? form.companyIndustry.trim() : null,
        companyLocation:
          requiresCompany && !form.companyId ? form.companyLocation.trim() : null,
        jobTitle: form.role === 'RECRUITER' ? form.jobTitle.trim() : null,
        department: form.role === 'RECRUITER' ? form.department.trim() : null,
      };
      await profileApi.createUser(payload);
      setForm(INITIAL_FORM);
      setSuccess('Account provisioned successfully and logged in audit history.');
      await loadData();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to create user account.');
      setError(typeof parsed === 'string' ? parsed : parsed.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleStatus = (targetUser) => {
    setStatusConfirmUser(targetUser);
  };

  const confirmToggleStatus = async () => {
    if (!statusConfirmUser) return;
    const nextActive = !statusConfirmUser.active;
    setError('');
    setSuccess('');
    setUpdatingStatus(true);
    try {
      await profileApi.updateUserStatus(statusConfirmUser.id, nextActive);
      setSuccess(
        `${statusConfirmUser.fullName} is now ${nextActive ? 'active' : 'deactivated'}.`
      );
      setStatusConfirmUser(null);
      await loadData();
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to update user status.');
      setError(typeof parsed === 'string' ? parsed : parsed.message);
      setStatusConfirmUser(null);
    } finally {
      setUpdatingStatus(false);
    }
  };

  const handleInspectUser = async (userId) => {
    setError('');
    try {
      const res = await profileApi.getUserDetail(userId);
      setDetailUser(res?.data || null);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load user details.').message);
    }
  };

  const openRoleModal = (u) => {
    setRoleModalUser(u);
    setConfirmRoleChange(false);
    setRoleForm({
      role: u.role,
      companyId: companies[0]?.id ? String(companies[0].id) : '',
      companyName: '',
      jobTitle: '',
      department: '',
    });
  };

  const isSameRole = Boolean(roleModalUser && roleForm.role === roleModalUser.role);

  const handleSaveRole = (e) => {
    e.preventDefault();
    if (!roleModalUser || isSameRole) return;
    setConfirmRoleChange(true);
  };

  const handleConfirmSaveRole = async () => {
    if (!roleModalUser || isSameRole) return;
    setError('');
    setSuccess('');
    setSavingRole(true);
    try {
      const requiresCompany = roleForm.role === 'RECRUITER' || roleForm.role === 'COMPANY_ADMIN';
      await profileApi.updateUserRole(roleModalUser.id, {
        role: roleForm.role,
        companyId:
          requiresCompany && roleForm.companyId ? Number(roleForm.companyId) : null,
        companyName:
          requiresCompany && !roleForm.companyId
            ? roleForm.companyName.trim() || null
            : null,
        jobTitle: roleForm.role === 'RECRUITER' ? roleForm.jobTitle.trim() || null : null,
        department: roleForm.role === 'RECRUITER' ? roleForm.department.trim() || null : null,
      });
      setRoleModalUser(null);
      setConfirmRoleChange(false);
      setSuccess(`Updated role for ${roleModalUser.fullName} to ${roleForm.role}.`);
      await loadData();
    } catch (err) {
      setConfirmRoleChange(false);
      setError(extractApiError(err, 'Unable to update user role.').message);
    } finally {
      setSavingRole(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 p-8 text-white shadow-md">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-500/20 px-3 py-1 text-xs font-semibold text-amber-200">
            <Shield className="h-3.5 w-3.5" />
            Administrator Console
          </span>
          <h1 className="mt-3 text-2xl font-bold tracking-tight sm:text-3xl">
            User, Role &amp; Governance Management
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-300">
            Provision accounts, search and manage user roles and status with last-admin protection,
            configure recruitment settings, review audit logs, and inspect operational reports.
          </p>
          <div className="mt-5 flex flex-wrap gap-3">
            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-500"
            >
              <Shield className="h-4 w-4" />
              Platform Governance
            </Link>
            <Link
              to="/manage/jobs"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Briefcase className="h-4 w-4" />
              Moderate Jobs
            </Link>
            <Link
              to="/admin/settings"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <Settings className="h-4 w-4" />
              Recruitment Settings
            </Link>
            <Link
              to="/admin/audit-logs"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <FileSearch className="h-4 w-4" />
              Audit History
            </Link>
            <Link
              to="/manage/reports"
              className="inline-flex items-center gap-2 rounded-xl border border-indigo-400/40 bg-white/10 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-white/20"
            >
              <BarChart3 className="h-4 w-4" />
              Operational Reports
            </Link>
          </div>
        </div>

        {(error || success) && (
          <div className="mt-6">
            {error && (
              <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}
            {success && (
              <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{success}</span>
              </div>
            )}
          </div>
        )}

        <div className="mt-8 grid gap-8 lg:grid-cols-12">
          {/* Provision New Account */}
          <section className="lg:col-span-5">
            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex items-center gap-2 text-slate-900">
                <UserPlus className="h-5 w-5 text-indigo-600" />
                <h2 className="text-lg font-semibold">Provision Account</h2>
              </div>

              <form onSubmit={handleCreateUser} className="mt-5 space-y-4">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Full Name</label>
                  <input
                    type="text"
                    required
                    value={form.fullName}
                    onChange={(e) => setForm((p) => ({ ...p, fullName: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Email</label>
                  <input
                    type="email"
                    required
                    value={form.email}
                    onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <label className="block text-sm font-medium text-slate-700">
                      Temporary Password
                    </label>
                    <input
                      type="password"
                      required
                      minLength={8}
                      value={form.password}
                      onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                    />
                  </div>
                  <div>
                    <label className="block text-sm font-medium text-slate-700">Role</label>
                    <select
                      value={form.role}
                      onChange={(e) => setForm((p) => ({ ...p, role: e.target.value }))}
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                    >
                      <option value="RECRUITER">RECRUITER</option>
                      <option value="COMPANY_ADMIN">COMPANY_ADMIN</option>
                      <option value="INTERVIEWER">INTERVIEWER</option>
                      <option value="SUPER_ADMIN">SUPER_ADMIN</option>
                      <option value="ADMIN">ADMIN (Legacy)</option>
                      <option value="CANDIDATE">CANDIDATE</option>
                    </select>
                  </div>
                </div>

                {(form.role === 'RECRUITER' || form.role === 'COMPANY_ADMIN') && (
                  <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
                    <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                      Organization Link ({form.role})
                    </p>
                    {companies.length > 0 && (
                      <div>
                        <label className="block text-xs font-medium text-slate-700">
                          Existing Company (optional)
                        </label>
                        <select
                          value={form.companyId}
                          onChange={(e) => setForm((p) => ({ ...p, companyId: e.target.value }))}
                          className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                        >
                          <option value="">-- Create new company below --</option>
                          {companies.map((c) => (
                            <option key={c.id} value={c.id}>
                              {c.name}
                            </option>
                          ))}
                        </select>
                      </div>
                    )}

                    {!form.companyId && (
                      <>
                        <div>
                          <label className="block text-xs font-medium text-slate-700">
                            Company Name
                          </label>
                          <input
                            type="text"
                            value={form.companyName}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, companyName: e.target.value }))
                            }
                            placeholder="Acme Technologies"
                            className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                          />
                        </div>
                        <div className="grid gap-3 sm:grid-cols-2">
                          <input
                            type="text"
                            value={form.companyIndustry}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, companyIndustry: e.target.value }))
                            }
                            placeholder="Industry"
                            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                          />
                          <input
                            type="text"
                            value={form.companyLocation}
                            onChange={(e) =>
                              setForm((p) => ({ ...p, companyLocation: e.target.value }))
                            }
                            placeholder="Location"
                            className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                          />
                        </div>
                      </>
                    )}

                    <div className="grid gap-3 sm:grid-cols-2">
                      <input
                        type="text"
                        value={form.jobTitle}
                        onChange={(e) => setForm((p) => ({ ...p, jobTitle: e.target.value }))}
                        placeholder="Job title (e.g. HR Lead)"
                        className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                      />
                      <input
                        type="text"
                        value={form.department}
                        onChange={(e) => setForm((p) => ({ ...p, department: e.target.value }))}
                        placeholder="Department"
                        className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                      />
                    </div>
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:opacity-60"
                >
                  {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
                  {submitting ? 'Provisioning...' : 'Create Account'}
                </button>
              </form>
            </div>
          </section>

          {/* Users Directory */}
          <section className="lg:col-span-7">
            <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-col justify-between gap-3">
                <div className="flex items-center gap-2 text-slate-900">
                  <Users className="h-5 w-5 text-indigo-600" />
                  <h2 className="text-lg font-semibold">Registered Accounts</h2>
                </div>
                <div className="grid gap-2.5 sm:grid-cols-4">
                  <div className="relative sm:col-span-2">
                    <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                    <input
                      type="text"
                      value={search}
                      onChange={(e) => {
                        setPage(0);
                        setSearch(e.target.value);
                      }}
                      placeholder="Search name or email..."
                      className="w-full rounded-xl border border-slate-300 py-1.5 pl-9 pr-3 text-sm"
                    />
                  </div>
                  <select
                    value={roleFilter}
                    onChange={(e) => {
                      setPage(0);
                      setRoleFilter(e.target.value);
                    }}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-700"
                  >
                    <option value="">All Roles</option>
                    <option value="CANDIDATE">CANDIDATE</option>
                    <option value="RECRUITER">RECRUITER</option>
                    <option value="COMPANY_ADMIN">COMPANY_ADMIN</option>
                    <option value="INTERVIEWER">INTERVIEWER</option>
                    <option value="SUPER_ADMIN">SUPER_ADMIN</option>
                    <option value="ADMIN">ADMIN</option>
                  </select>
                  <select
                    value={statusFilter}
                    onChange={(e) => {
                      setPage(0);
                      setStatusFilter(e.target.value);
                    }}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-700"
                  >
                    <option value="">All Statuses</option>
                    <option value="true">Active</option>
                    <option value="false">Deactivated</option>
                  </select>
                </div>
              </div>

              {loading ? (
                <div className="mt-6 flex items-center gap-2 text-sm text-slate-500">
                  <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
                  <span>Loading accounts...</span>
                </div>
              ) : pageData.items.length === 0 ? (
                <p className="mt-6 text-sm text-slate-500">No matching user accounts found.</p>
              ) : (
                <>
                  <div className="mt-5 overflow-x-auto">
                    <table className="w-full text-left text-sm">
                      <thead>
                        <tr className="border-b border-slate-200 text-xs font-semibold uppercase tracking-wide text-slate-500">
                          <th className="py-2.5 pr-3">User</th>
                          <th className="py-2.5 pr-3">Role</th>
                          <th className="py-2.5 pr-3">Status</th>
                          <th className="py-2.5 text-right">Actions</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {pageData.items.map((u) => {
                          const isSelf = currentUser?.id === u.id;
                          return (
                            <tr key={u.id}>
                              <td className="py-3 pr-3">
                                <div className="font-medium text-slate-900">{u.fullName}</div>
                                <div className="text-xs text-slate-500">{u.email}</div>
                              </td>
                              <td className="py-3 pr-3">
                                <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-semibold text-slate-700">
                                  {u.role}
                                </span>
                              </td>
                              <td className="py-3 pr-3">
                                <span
                                  className={`rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                                    u.active
                                      ? 'bg-emerald-50 text-emerald-700'
                                      : 'bg-rose-50 text-rose-700'
                                  }`}
                                >
                                  {u.active ? 'Active' : 'Deactivated'}
                                </span>
                              </td>
                              <td className="py-3 text-right">
                                <div className="inline-flex items-center gap-1.5">
                                  <button
                                    type="button"
                                    onClick={() => handleInspectUser(u.id)}
                                    className="rounded-lg border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50"
                                    title="View user details"
                                  >
                                    <Eye className="h-3.5 w-3.5" />
                                  </button>
                                  <button
                                    type="button"
                                    disabled={isSelf}
                                    onClick={() => openRoleModal(u)}
                                    className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
                                  >
                                    <UserCog className="h-3.5 w-3.5" />
                                    Role
                                  </button>
                                  <button
                                    type="button"
                                    disabled={isSelf}
                                    onClick={() => handleToggleStatus(u)}
                                    className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-40"
                                  >
                                    {u.active ? 'Deactivate' : 'Activate'}
                                  </button>
                                </div>
                              </td>
                            </tr>
                          );
                        })}
                      </tbody>
                    </table>
                  </div>

                  <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs text-slate-600">
                    <span>
                      Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements}{' '}
                      users)
                    </span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        disabled={pageData.page <= 0}
                        onClick={() => setPage((p) => Math.max(0, p - 1))}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 font-semibold hover:bg-slate-50 disabled:opacity-40"
                      >
                        <ChevronLeft className="h-3.5 w-3.5" />
                        Prev
                      </button>
                      <button
                        type="button"
                        disabled={pageData.page + 1 >= pageData.totalPages}
                        onClick={() => setPage((p) => p + 1)}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 font-semibold hover:bg-slate-50 disabled:opacity-40"
                      >
                        Next
                        <ChevronRight className="h-3.5 w-3.5" />
                      </button>
                    </div>
                  </div>
                </>
              )}
            </div>
          </section>
        </div>
      </main>

      <Footer />

      {/* User Detail Modal */}
      {detailUser && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h2 className="text-lg font-bold text-slate-900">User Account Details</h2>
              <button
                type="button"
                onClick={() => setDetailUser(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <dl className="mt-4 space-y-2 text-sm">
              <div className="flex justify-between">
                <dt className="text-slate-500">Full Name</dt>
                <dd className="font-semibold text-slate-900">{detailUser.fullName}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-slate-500">Email</dt>
                <dd className="text-slate-800">{detailUser.email}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-slate-500">Role</dt>
                <dd className="font-semibold text-indigo-700">{detailUser.role}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-slate-500">Status</dt>
                <dd>{detailUser.active ? 'Active' : 'Deactivated'}</dd>
              </div>
              {detailUser.companyName && (
                <div className="flex justify-between">
                  <dt className="text-slate-500">Company</dt>
                  <dd className="text-slate-800">{detailUser.companyName}</dd>
                </div>
              )}
              {detailUser.jobTitle && (
                <div className="flex justify-between">
                  <dt className="text-slate-500">Title / Headline</dt>
                  <dd className="text-slate-800">{detailUser.jobTitle}</dd>
                </div>
              )}
              {detailUser.department && (
                <div className="flex justify-between">
                  <dt className="text-slate-500">Department</dt>
                  <dd className="text-slate-800">{detailUser.department}</dd>
                </div>
              )}
              {detailUser.location && (
                <div className="flex justify-between">
                  <dt className="text-slate-500">Location</dt>
                  <dd className="text-slate-800">{detailUser.location}</dd>
                </div>
              )}
              <div className="flex justify-between">
                <dt className="text-slate-500">Created</dt>
                <dd className="text-xs text-slate-600">{formatDateTime(detailUser.createdAt)}</dd>
              </div>
            </dl>
          </div>
        </div>
      )}

      {/* Update Role Modal */}
      {roleModalUser && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="update-role-modal-title"
        >
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h2 id="update-role-modal-title" className="text-lg font-bold text-slate-900">
                  Update User Role
                </h2>
                <p className="text-xs text-slate-500">
                  {roleModalUser.fullName} ({roleModalUser.email})
                </p>
              </div>
              <button
                type="button"
                aria-label="Close update role dialog"
                onClick={() => {
                  setRoleModalUser(null);
                  setConfirmRoleChange(false);
                }}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleSaveRole} className="mt-4 space-y-4">
              <div>
                <label className="block text-xs font-medium text-slate-700">Target Role</label>
                <select
                  value={roleForm.role}
                  onChange={(e) => {
                    setConfirmRoleChange(false);
                    setRoleForm((p) => ({ ...p, role: e.target.value }));
                  }}
                  className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                >
                  <option value="CANDIDATE">CANDIDATE</option>
                  <option value="INTERVIEWER">INTERVIEWER</option>
                  <option value="RECRUITER">RECRUITER</option>
                  <option value="COMPANY_ADMIN">COMPANY_ADMIN</option>
                  <option value="SUPER_ADMIN">SUPER_ADMIN</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
                {isSameRole && (
                  <p className="mt-1.5 text-xs text-slate-500">
                    Selected role matches the user&apos;s current role ({roleModalUser.role}). No change needed.
                  </p>
                )}
              </div>

              {(roleForm.role === 'RECRUITER' || roleForm.role === 'COMPANY_ADMIN') && (
                <div className="space-y-3 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs">
                  <p className="font-semibold text-slate-600">
                    Company Assignment
                  </p>
                  {companies.length > 0 && (
                    <select
                      value={roleForm.companyId}
                      onChange={(e) => {
                        setConfirmRoleChange(false);
                        setRoleForm((p) => ({ ...p, companyId: e.target.value }));
                      }}
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                    >
                      <option value="">-- Enter new company below --</option>
                      {companies.map((c) => (
                        <option key={c.id} value={c.id}>
                          {c.name}
                        </option>
                      ))}
                    </select>
                  )}
                  {!roleForm.companyId && (
                    <input
                      type="text"
                      placeholder="New company name"
                      value={roleForm.companyName}
                      onChange={(e) => {
                        setConfirmRoleChange(false);
                        setRoleForm((p) => ({ ...p, companyName: e.target.value }));
                      }}
                      className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                    />
                  )}
                  <input
                    type="text"
                    placeholder="Job title (optional)"
                    value={roleForm.jobTitle}
                    onChange={(e) => setRoleForm((p) => ({ ...p, jobTitle: e.target.value }))}
                    className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                  />
                </div>
              )}

              {confirmRoleChange ? (
                <div
                  role="alertdialog"
                  aria-labelledby="confirm-role-change-heading"
                  className="space-y-3 rounded-xl border border-amber-200 bg-amber-50 p-3.5 text-xs text-amber-900"
                >
                  <p id="confirm-role-change-heading" className="font-semibold">
                    Confirm Role Change
                  </p>
                  <p>
                    Change <strong>{roleModalUser.fullName}</strong> from{' '}
                    <span className="font-semibold">{roleModalUser.role}</span> to{' '}
                    <span className="font-semibold">{roleForm.role}</span>?
                  </p>
                  <div className="flex justify-end gap-2">
                    <button
                      type="button"
                      disabled={savingRole}
                      onClick={() => setConfirmRoleChange(false)}
                      className="rounded-lg border border-amber-300 bg-white px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      Cancel
                    </button>
                    <button
                      type="button"
                      disabled={savingRole}
                      onClick={handleConfirmSaveRole}
                      className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                    >
                      {savingRole && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                      Confirm
                    </button>
                  </div>
                </div>
              ) : (
                <div className="flex justify-end gap-2 border-t border-slate-100 pt-3">
                  <button
                    type="button"
                    onClick={() => {
                      setRoleModalUser(null);
                      setConfirmRoleChange(false);
                    }}
                    className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={savingRole || isSameRole}
                    className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                  >
                    {savingRole && <Loader2 className="h-4 w-4 animate-spin" />}
                    Update Role
                  </button>
                </div>
              )}
            </form>
          </div>
        </div>
      )}

      {/* Account Status Confirmation Modal */}
      {statusConfirmUser && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-user-status-title"
        >
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-xl">
            <h2 id="confirm-user-status-title" className="text-lg font-bold text-slate-900">
              {statusConfirmUser.active ? 'Deactivate Account' : 'Activate Account'}
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              Are you sure you want to{' '}
              <span className="font-semibold text-slate-800">
                {statusConfirmUser.active ? 'deactivate' : 'activate'}
              </span>{' '}
              the account for{' '}
              <span className="font-semibold text-slate-900">{statusConfirmUser.fullName}</span> (
              {statusConfirmUser.email})?
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                disabled={updatingStatus}
                onClick={() => setStatusConfirmUser(null)}
                className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={updatingStatus}
                onClick={confirmToggleStatus}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
                  statusConfirmUser.active
                    ? 'bg-rose-600 hover:bg-rose-700'
                    : 'bg-emerald-600 hover:bg-emerald-700'
                }`}
              >
                {updatingStatus && <Loader2 className="h-4 w-4 animate-spin" />}
                Confirm
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
