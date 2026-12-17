import {
  AlertCircle,
  CheckCircle2,
  ClipboardCopy,
  History,
  Loader2,
  MailPlus,
  RefreshCw,
  Search,
  ShieldCheck,
  UserCheck,
  UserCog,
  UserX,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDate } from '../../utils/formatters';

const ROLE_OPTIONS = [
  {
    value: 'COMPANY_ADMIN',
    label: 'Company Admin',
    summary: 'Manage company settings, users, roles, and all company hiring activity.',
    badge: 'bg-emerald-50 text-emerald-800 border-emerald-200',
  },
  {
    value: 'RECRUITER',
    label: 'Recruiter / HR',
    summary: 'Manage assigned job openings and candidates; access hiring workflows for those assignments.',
    badge: 'bg-amber-50 text-amber-800 border-amber-200',
  },
  {
    value: 'INTERVIEWER',
    label: 'Interviewer',
    summary: 'View assigned interviews and candidate details to submit evaluations; cannot manage users, jobs, or settings.',
    badge: 'bg-violet-50 text-violet-800 border-violet-200',
  },
];

function getRoleMeta(role) {
  return ROLE_OPTIONS.find((opt) => opt.value === role) || ROLE_OPTIONS[1];
}

function getInvitationBadge(status) {
  switch (status) {
    case 'PENDING':
      return 'border-amber-200 bg-amber-50 text-amber-800';
    case 'ACCEPTED':
      return 'border-emerald-200 bg-emerald-50 text-emerald-800';
    case 'REVOKED':
      return 'border-rose-200 bg-rose-50 text-rose-800';
    case 'EXPIRED':
      return 'border-slate-200 bg-slate-100 text-slate-600';
    default:
      return 'border-slate-200 bg-slate-50 text-slate-700';
  }
}

export default function CompanyTeamAccessPage() {
  const { user: currentUser } = useAuth();
  const [teamData, setTeamData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [search, setSearch] = useState('');
  const [roleFilter, setRoleFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState('');

  const [inviteOpen, setInviteOpen] = useState(false);
  const [inviteForm, setInviteForm] = useState({ email: '', fullName: '', role: 'RECRUITER' });
  const [inviting, setInviting] = useState(false);

  const [confirmAction, setConfirmAction] = useState(null);
  const [processingAction, setProcessingAction] = useState(false);

  const loadTeamAccess = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getCompanyTeamAccess();
      setTeamData(res.data);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load company team access.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadTeamAccess();
  }, [loadTeamAccess]);

  const activeAdminCount = useMemo(() => {
    if (!teamData?.members) return 0;
    return teamData.members.filter((m) => m.role === 'COMPANY_ADMIN' && m.active).length;
  }, [teamData]);

  const filteredMembers = useMemo(() => {
    const members = teamData?.members || [];
    const q = search.trim().toLowerCase();
    return members.filter((m) => {
      const matchesText =
        !q ||
        m.fullName?.toLowerCase().includes(q) ||
        m.email?.toLowerCase().includes(q);
      const matchesRole = !roleFilter || m.role === roleFilter;
      const matchesStatus =
        !statusFilter ||
        (statusFilter === 'ACTIVE' && m.active) ||
        (statusFilter === 'DEACTIVATED' && !m.active);
      return matchesText && matchesRole && matchesStatus;
    });
  }, [teamData, search, roleFilter, statusFilter]);

  const handleInviteSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setInviting(true);
    try {
      const res = await recruitmentApi.inviteCompanyMember({
        email: inviteForm.email.trim(),
        fullName: inviteForm.fullName.trim(),
        role: inviteForm.role,
      });
      setInviteOpen(false);
      setInviteForm({ email: '', fullName: '', role: 'RECRUITER' });
      setNotice(`Invitation sent to ${res.data?.email || inviteForm.email} as ${getRoleMeta(inviteForm.role).label}.`);
      await loadTeamAccess();
    } catch (err) {
      setError(extractApiError(err, 'Unable to send invitation.').message);
    } finally {
      setInviting(false);
    }
  };

  const handleConfirmAction = async () => {
    if (!confirmAction) return;
    setError('');
    setNotice('');
    setProcessingAction(true);
    try {
      if (confirmAction.type === 'ROLE_CHANGE') {
        await recruitmentApi.updateCompanyMemberRole(confirmAction.member.userId, confirmAction.nextRole);
        setNotice(
          `Updated ${confirmAction.member.fullName}'s role to ${getRoleMeta(confirmAction.nextRole).label}.`
        );
      } else if (confirmAction.type === 'STATUS_CHANGE') {
        await recruitmentApi.updateCompanyMemberStatus(confirmAction.member.userId, confirmAction.nextActive);
        setNotice(
          `${confirmAction.member.fullName}'s account has been ${confirmAction.nextActive ? 'reactivated' : 'deactivated'}.`
        );
      } else if (confirmAction.type === 'REVOKE_INVITE') {
        await recruitmentApi.revokeCompanyInvitation(confirmAction.invitation.id);
        setNotice(`Revoked invitation for ${confirmAction.invitation.email}.`);
      } else if (confirmAction.type === 'RESEND_INVITE') {
        await recruitmentApi.resendCompanyInvitation(confirmAction.invitation.id);
        setNotice(`Resent invitation to ${confirmAction.invitation.email}.`);
      }
      setConfirmAction(null);
      await loadTeamAccess();
    } catch (err) {
      setError(extractApiError(err, 'Unable to complete access update.').message);
      setConfirmAction(null);
    } finally {
      setProcessingAction(false);
    }
  };

  const handleCopyInviteLink = async (token) => {
    const link = `${window.location.origin}/accept-invitation?token=${encodeURIComponent(token)}`;
    try {
      await navigator.clipboard.writeText(link);
      setNotice('Invitation link copied to clipboard.');
    } catch {
      setNotice(`Share this invitation link: ${link}`);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 space-y-6 px-4 py-8 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <div className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-800">
              <ShieldCheck className="h-3.5 w-3.5" />
              Company Admin Access Control
            </div>
            <h1 className="mt-2 text-2xl font-bold text-slate-900">
              Team &amp; Role Management{teamData?.companyName ? ` — ${teamData.companyName}` : ''}
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Manage team roles, account status, and invitations scoped strictly to your company.
            </p>
          </div>
          <button
            type="button"
            onClick={() => {
              setError('');
              setNotice('');
              setInviteOpen(true);
            }}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700"
          >
            <MailPlus className="h-4 w-4" />
            Invite User
          </button>
        </div>

        {notice && (
          <div
            role="status"
            className="flex items-center gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800"
          >
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{notice}</span>
          </div>
        )}

        {error && (
          <div
            role="alert"
            className="flex items-center gap-2.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-800"
          >
            <AlertCircle className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        {/* Role Permissions Guide */}
        <section aria-label="Role definitions" className="grid gap-4 md:grid-cols-3">
          {ROLE_OPTIONS.map((role) => (
            <div key={role.value} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${role.badge}`}>
                {role.label}
              </span>
              <p className="mt-2 text-xs leading-relaxed text-slate-600">{role.summary}</p>
            </div>
          ))}
        </section>

        {loading ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-600">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading company users and invitations...
          </div>
        ) : (
          <>
            {/* Company Users Table */}
            <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="text-base font-bold text-slate-900">
                    Company Users ({filteredMembers.length})
                  </h2>
                  <p className="text-xs text-slate-500">
                    Active Company Admins: {activeAdminCount}. At least one active Company Admin is always required.
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <div className="relative">
                    <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
                    <input
                      type="text"
                      value={search}
                      onChange={(e) => setSearch(e.target.value)}
                      placeholder="Search name or email..."
                      aria-label="Search company users"
                      className="rounded-xl border border-slate-200 py-2 pl-9 pr-3 text-xs text-slate-800 focus:border-indigo-500 focus:outline-none"
                    />
                  </div>
                  <select
                    value={roleFilter}
                    onChange={(e) => setRoleFilter(e.target.value)}
                    aria-label="Filter by role"
                    className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-700 focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">All Roles</option>
                    {ROLE_OPTIONS.map((r) => (
                      <option key={r.value} value={r.value}>
                        {r.label}
                      </option>
                    ))}
                  </select>
                  <select
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                    aria-label="Filter by account status"
                    className="rounded-xl border border-slate-200 px-3 py-2 text-xs text-slate-700 focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">All Statuses</option>
                    <option value="ACTIVE">Active</option>
                    <option value="DEACTIVATED">Deactivated</option>
                  </select>
                </div>
              </div>

              {filteredMembers.length === 0 ? (
                <div className="mt-4 rounded-xl border border-dashed border-slate-200 py-10 text-center text-sm text-slate-500">
                  No company users match your current filter.
                </div>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead>
                      <tr className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                        <th className="py-3 pr-4">User</th>
                        <th className="px-3 py-3">Role</th>
                        <th className="px-3 py-3">Account Status</th>
                        <th className="px-3 py-3">Invitation</th>
                        <th className="px-3 py-3">Assigned Jobs</th>
                        <th className="py-3 pl-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {filteredMembers.map((member) => {
                        const isLastAdmin =
                          member.role === 'COMPANY_ADMIN' && member.active && activeAdminCount <= 1;
                        const isSelf = currentUser?.id === member.userId;
                        const roleMeta = getRoleMeta(member.role);

                        return (
                          <tr key={member.userId} className="hover:bg-slate-50/70">
                            <td className="py-3.5 pr-4">
                              <div className="font-semibold text-slate-900">
                                {member.fullName}
                                {isSelf && (
                                  <span className="ml-2 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-semibold text-slate-600">
                                    You
                                  </span>
                                )}
                              </div>
                              <div className="text-xs text-slate-500">{member.email}</div>
                            </td>
                            <td className="px-3 py-3.5">
                              <select
                                aria-label={`Change role for ${member.fullName}`}
                                value={member.role}
                                disabled={isLastAdmin}
                                title={
                                  isLastAdmin
                                    ? 'Cannot demote the last active Company Admin'
                                    : 'Change user role'
                                }
                                onChange={(e) => {
                                  const nextRole = e.target.value;
                                  if (nextRole !== member.role) {
                                    setConfirmAction({
                                      type: 'ROLE_CHANGE',
                                      member,
                                      nextRole,
                                    });
                                  }
                                }}
                                className={`rounded-lg border px-2.5 py-1.5 text-xs font-semibold focus:border-indigo-500 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60 ${roleMeta.badge}`}
                              >
                                {ROLE_OPTIONS.map((r) => (
                                  <option key={r.value} value={r.value}>
                                    {r.label}
                                  </option>
                                ))}
                              </select>
                            </td>
                            <td className="px-3 py-3.5">
                              <span
                                className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                                  member.active
                                    ? 'border-emerald-200 bg-emerald-50 text-emerald-800'
                                    : 'border-rose-200 bg-rose-50 text-rose-800'
                                }`}
                              >
                                {member.active ? 'Active' : 'Deactivated'}
                              </span>
                            </td>
                            <td className="px-3 py-3.5">
                              <span className="inline-flex items-center rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-800">
                                {member.invitationStatus || 'ACCEPTED'}
                              </span>
                            </td>
                            <td className="px-3 py-3.5 text-xs font-medium text-slate-700">
                              {member.assignedJobsCount}
                            </td>
                            <td className="py-3.5 pl-3 text-right">
                              <button
                                type="button"
                                disabled={isLastAdmin}
                                title={
                                  isLastAdmin
                                    ? 'Cannot deactivate the last active Company Admin'
                                    : member.active
                                    ? 'Deactivate account'
                                    : 'Reactivate account'
                                }
                                onClick={() =>
                                  setConfirmAction({
                                    type: 'STATUS_CHANGE',
                                    member,
                                    nextActive: !member.active,
                                  })
                                }
                                className={`inline-flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-semibold transition disabled:cursor-not-allowed disabled:opacity-50 ${
                                  member.active
                                    ? 'border-rose-200 bg-rose-50 text-rose-700 hover:bg-rose-100'
                                    : 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
                                }`}
                              >
                                {member.active ? (
                                  <>
                                    <UserX className="h-3.5 w-3.5" />
                                    Deactivate
                                  </>
                                ) : (
                                  <>
                                    <UserCheck className="h-3.5 w-3.5" />
                                    Reactivate
                                  </>
                                )}
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Invitations Table */}
            <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center justify-between gap-3">
                <div>
                  <h2 className="text-base font-bold text-slate-900">
                    Invitations ({teamData?.invitations?.length || 0})
                  </h2>
                  <p className="text-xs text-slate-500">
                    Track pending, accepted, revoked, and expired invitations for your company.
                  </p>
                </div>
              </div>

              {!teamData?.invitations || teamData.invitations.length === 0 ? (
                <div className="mt-4 rounded-xl border border-dashed border-slate-200 py-10 text-center text-sm text-slate-500">
                  No invitations have been sent yet. Click <strong>Invite User</strong> to add team members.
                </div>
              ) : (
                <div className="mt-4 overflow-x-auto">
                  <table className="min-w-full divide-y divide-slate-200 text-left text-sm">
                    <thead>
                      <tr className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                        <th className="py-3 pr-4">Invitee</th>
                        <th className="px-3 py-3">Assigned Role</th>
                        <th className="px-3 py-3">Status</th>
                        <th className="px-3 py-3">Expires</th>
                        <th className="py-3 pl-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100">
                      {teamData.invitations.map((inv) => (
                        <tr key={inv.id} className="hover:bg-slate-50/70">
                          <td className="py-3.5 pr-4">
                            <div className="font-semibold text-slate-900">
                              {inv.fullName || inv.email}
                            </div>
                            <div className="text-xs text-slate-500">
                              {inv.email} • Invited by {inv.invitedByName}
                            </div>
                          </td>
                          <td className="px-3 py-3.5">
                            <span
                              className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                                getRoleMeta(inv.role).badge
                              }`}
                            >
                              {getRoleMeta(inv.role).label}
                            </span>
                          </td>
                          <td className="px-3 py-3.5">
                            <span
                              className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getInvitationBadge(
                                inv.status
                              )}`}
                            >
                              {inv.status}
                            </span>
                          </td>
                          <td className="px-3 py-3.5 text-xs text-slate-600">
                            {formatDate(inv.expiresAt)}
                          </td>
                          <td className="py-3.5 pl-3 text-right">
                            <div className="inline-flex flex-wrap justify-end gap-2">
                              {inv.status === 'PENDING' && (
                                <button
                                  type="button"
                                  onClick={() => handleCopyInviteLink(inv.token)}
                                  className="inline-flex items-center gap-1 rounded-lg border border-slate-200 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50"
                                >
                                  <ClipboardCopy className="h-3.5 w-3.5" />
                                  Copy Link
                                </button>
                              )}
                              {(inv.status === 'PENDING' || inv.status === 'EXPIRED') && (
                                <button
                                  type="button"
                                  onClick={() =>
                                    setConfirmAction({ type: 'RESEND_INVITE', invitation: inv })
                                  }
                                  className="inline-flex items-center gap-1 rounded-lg border border-indigo-200 bg-indigo-50 px-2.5 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                                >
                                  <RefreshCw className="h-3.5 w-3.5" />
                                  Resend
                                </button>
                              )}
                              {inv.status === 'PENDING' && (
                                <button
                                  type="button"
                                  onClick={() =>
                                    setConfirmAction({ type: 'REVOKE_INVITE', invitation: inv })
                                  }
                                  className="inline-flex items-center gap-1 rounded-lg border border-rose-200 bg-rose-50 px-2.5 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                                >
                                  <XCircle className="h-3.5 w-3.5" />
                                  Revoke
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </section>

            {/* Recent Access Audit Log */}
            <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex items-center gap-2">
                <History className="h-4 w-4 text-slate-500" />
                <h2 className="text-base font-bold text-slate-900">Access Audit Log</h2>
              </div>
              {!teamData?.auditLogs || teamData.auditLogs.length === 0 ? (
                <p className="mt-3 text-sm text-slate-500">No team access changes recorded yet.</p>
              ) : (
                <ul className="mt-4 divide-y divide-slate-100">
                  {teamData.auditLogs.map((log) => (
                    <li key={log.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-xs">
                      <div>
                        <span className="mr-2 rounded bg-slate-100 px-2 py-0.5 font-mono text-[11px] font-semibold text-slate-700">
                          {log.action}
                        </span>
                        <span className="font-medium text-slate-800">{log.summary}</span>
                      </div>
                      <div className="text-slate-500">
                        {log.actorEmail} • {formatDate(log.createdAt)}
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )}
      </main>

      {/* Invite Modal */}
      {inviteOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="invite-member-title"
        >
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl">
            <div className="flex items-center gap-2">
              <UserCog className="h-5 w-5 text-indigo-600" />
              <h2 id="invite-member-title" className="text-lg font-bold text-slate-900">
                Invite Team Member
              </h2>
            </div>
            <p className="mt-1 text-xs text-slate-600">
              Send a company-scoped invitation and assign their initial role.
            </p>
            <form onSubmit={handleInviteSubmit} className="mt-4 space-y-4">
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Work Email *
                </label>
                <input
                  type="email"
                  required
                  value={inviteForm.email}
                  onChange={(e) => setInviteForm((prev) => ({ ...prev, email: e.target.value }))}
                  placeholder="teammate@company.com"
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Full Name
                </label>
                <input
                  type="text"
                  value={inviteForm.fullName}
                  onChange={(e) => setInviteForm((prev) => ({ ...prev, fullName: e.target.value }))}
                  placeholder="Optional display name"
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                  Role *
                </label>
                <select
                  value={inviteForm.role}
                  onChange={(e) => setInviteForm((prev) => ({ ...prev, role: e.target.value }))}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                >
                  {ROLE_OPTIONS.map((r) => (
                    <option key={r.value} value={r.value}>
                      {r.label}
                    </option>
                  ))}
                </select>
                <p className="mt-1.5 text-xs text-slate-500">
                  {getRoleMeta(inviteForm.role).summary}
                </p>
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setInviteOpen(false)}
                  disabled={inviting}
                  className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={inviting}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {inviting && <Loader2 className="h-4 w-4 animate-spin" />}
                  Send Invitation
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Confirmation Modal */}
      {confirmAction && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4 backdrop-blur-sm"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-access-title"
        >
          <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl">
            <h2 id="confirm-access-title" className="text-lg font-bold text-slate-900">
              {confirmAction.type === 'ROLE_CHANGE' && 'Confirm Role Change'}
              {confirmAction.type === 'STATUS_CHANGE' &&
                (confirmAction.nextActive ? 'Confirm Reactivation' : 'Confirm Deactivation')}
              {confirmAction.type === 'REVOKE_INVITE' && 'Confirm Revoke Invitation'}
              {confirmAction.type === 'RESEND_INVITE' && 'Confirm Resend Invitation'}
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              {confirmAction.type === 'ROLE_CHANGE' &&
                `Change ${confirmAction.member.fullName}'s role from ${
                  getRoleMeta(confirmAction.member.role).label
                } to ${getRoleMeta(confirmAction.nextRole).label}?`}
              {confirmAction.type === 'STATUS_CHANGE' &&
                (confirmAction.nextActive
                  ? `Reactivate ${confirmAction.member.fullName}'s account so they can sign in again?`
                  : `Deactivate ${confirmAction.member.fullName}'s account? They will immediately lose access.`)}
              {confirmAction.type === 'REVOKE_INVITE' &&
                `Revoke the pending invitation for ${confirmAction.invitation.email}? They will no longer be able to use the invite link.`}
              {confirmAction.type === 'RESEND_INVITE' &&
                `Generate a fresh 7-day invitation link for ${confirmAction.invitation.email}?`}
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmAction(null)}
                disabled={processingAction}
                className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleConfirmAction}
                disabled={processingAction}
                className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${
                  confirmAction.type === 'REVOKE_INVITE' ||
                  (confirmAction.type === 'STATUS_CHANGE' && !confirmAction.nextActive)
                    ? 'bg-rose-600 hover:bg-rose-700'
                    : 'bg-indigo-600 hover:bg-indigo-700'
                }`}
              >
                {processingAction && <Loader2 className="h-4 w-4 animate-spin" />}
                Confirm
              </button>
            </div>
          </div>
        </div>
      )}

      <Footer />
    </div>
  );
}
