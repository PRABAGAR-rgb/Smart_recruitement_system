import {
  AlertCircle,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  Loader2,
  Lock,
  Plus,
  Save,
  Search,
  ShieldCheck,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatDate,
  formatDateTime,
  formatEnumLabel,
  getOnboardingStatusBadge,
} from '../../utils/formatters';

export default function ManageOnboardingPage() {
  const [handoffs, setHandoffs] = useState([]);
  const [staffOptions, setStaffOptions] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [savingMeta, setSavingMeta] = useState(false);
  const [addingTask, setAddingTask] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [metaForm, setMetaForm] = useState({
    targetStartDate: '',
    handoffOwnerUserId: '',
    candidateWelcomeMessage: '',
    summaryNotes: '',
  });

  const [newTask, setNewTask] = useState({
    title: '',
    description: '',
    ownerUserId: '',
    ownerLabel: 'Recruiter',
    dueDate: '',
    candidateVisible: false,
  });

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [handoffRes, staffRes] = await Promise.all([
        recruitmentApi.listManagedOnboarding(),
        recruitmentApi.listOnboardingStaffOptions(),
      ]);
      const list = handoffRes?.data || [];
      setHandoffs(list);
      setStaffOptions(staffRes?.data || []);
      setSelectedId((prev) => {
        if (prev && list.some((item) => item.id === prev)) return prev;
        return list[0]?.id ?? null;
      });
    } catch (err) {
      setError(extractApiError(err, 'Unable to load onboarding handoffs.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const selected = handoffs.find((h) => h.id === selectedId) || null;

  useEffect(() => {
    if (selected) {
      setMetaForm({
        targetStartDate: selected.targetStartDate || '',
        handoffOwnerUserId: selected.handoffOwnerUserId ? String(selected.handoffOwnerUserId) : '',
        candidateWelcomeMessage: selected.candidateWelcomeMessage || '',
        summaryNotes: selected.summaryNotes || '',
      });
    }
  }, [selected]);

  const replaceHandoff = (updated) => {
    setHandoffs((prev) => prev.map((h) => (h.id === updated.id ? updated : h)));
  };

  const handleSaveMeta = async (e) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    setNotice('');
    setSavingMeta(true);
    try {
      const res = await recruitmentApi.updateOnboardingHandoff(selected.id, {
        targetStartDate: metaForm.targetStartDate,
        handoffOwnerUserId: metaForm.handoffOwnerUserId ? Number(metaForm.handoffOwnerUserId) : null,
        candidateWelcomeMessage: metaForm.candidateWelcomeMessage,
        summaryNotes: metaForm.summaryNotes,
      });
      if (res?.data) replaceHandoff(res.data);
      setNotice('Onboarding handoff details saved.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to update onboarding handoff.').message);
    } finally {
      setSavingMeta(false);
    }
  };

  const handleTaskStatusChange = async (task, nextStatus) => {
    if (!selected) return;
    setError('');
    setNotice('');
    try {
      const res = await recruitmentApi.updateOnboardingTask(selected.id, task.id, {
        status: nextStatus,
      });
      if (res?.data) replaceHandoff(res.data);
      setNotice(`Task "${task.title}" updated to ${formatEnumLabel(nextStatus)}.`);
    } catch (err) {
      setError(extractApiError(err, 'Unable to update onboarding task.').message);
    }
  };

  const handleAddTask = async (e) => {
    e.preventDefault();
    if (!selected || !newTask.title.trim()) return;
    setError('');
    setNotice('');
    setAddingTask(true);
    try {
      const res = await recruitmentApi.addOnboardingTask(selected.id, {
        title: newTask.title,
        description: newTask.description,
        ownerUserId: newTask.ownerUserId ? Number(newTask.ownerUserId) : null,
        ownerLabel: newTask.ownerLabel,
        dueDate: newTask.dueDate || null,
        candidateVisible: newTask.candidateVisible,
      });
      if (res?.data) replaceHandoff(res.data);
      setNewTask({
        title: '',
        description: '',
        ownerUserId: '',
        ownerLabel: 'Recruiter',
        dueDate: '',
        candidateVisible: false,
      });
      setNotice('Onboarding task added.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to add onboarding task.').message);
    } finally {
      setAddingTask(false);
    }
  };

  const filtered = handoffs.filter((h) => {
    const matchesStatus = !statusFilter || h.status === statusFilter;
    const q = search.trim().toLowerCase();
    const matchesText =
      !q ||
      h.candidateName?.toLowerCase().includes(q) ||
      h.jobTitle?.toLowerCase().includes(q) ||
      h.companyName?.toLowerCase().includes(q);
    return matchesStatus && matchesText;
  });

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            Onboarding Handoff &amp; Task Tracking
          </h1>
          <p className="mt-1 text-sm text-slate-600">
            Automatically created when a candidate accepts an offer. Track non-sensitive readiness
            tasks, owners, due dates, and completion status.
          </p>
        </div>

        <div className="mt-4 flex items-start gap-2.5 rounded-xl border border-sky-200 bg-sky-50 px-4 py-3 text-xs text-sky-900">
          <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-sky-600" />
          <span>
            Privacy guardrail: Onboarding checklists track logistics, equipment requests, and
            orientation tasks only. Do not store national IDs, banking details, or tax documents
            here.
          </span>
        </div>

        {(error || notice) && (
          <div className="mt-4 space-y-2">
            {error && (
              <div className="flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}
            {notice && (
              <div className="flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{notice}</span>
              </div>
            )}
          </div>
        )}

        <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3.5 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by candidate, role, or company..."
              className="w-full rounded-xl border border-slate-200 py-2 pl-10 pr-3 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm sm:w-48"
          >
            <option value="">All Handoff States</option>
            <option value="PENDING">Pending</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="COMPLETED">Completed</option>
          </select>
        </div>

        {loading ? (
          <div className="mt-10 flex items-center justify-center gap-2 text-slate-600">
            <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
            <span>Loading onboarding handoffs...</span>
          </div>
        ) : filtered.length === 0 ? (
          <div className="mt-8 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
            <ClipboardCheck className="mx-auto h-10 w-10 text-slate-300" />
            <h2 className="mt-3 text-base font-semibold text-slate-900">
              No onboarding handoffs yet
            </h2>
            <p className="mt-1 text-sm text-slate-500">
              An onboarding handoff record is automatically generated once a candidate accepts an
              offer.
            </p>
          </div>
        ) : (
          <div className="mt-6 grid gap-6 lg:grid-cols-3">
            <div className="space-y-3">
              {filtered.map((handoff) => (
                <button
                  key={handoff.id}
                  type="button"
                  onClick={() => setSelectedId(handoff.id)}
                  className={`w-full rounded-2xl border p-4 text-left transition ${
                    handoff.id === selected?.id
                      ? 'border-indigo-500 bg-indigo-50/40 shadow-sm'
                      : 'border-slate-200 bg-white hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-semibold text-slate-900">{handoff.candidateName}</p>
                      <p className="text-xs text-slate-500">
                        {handoff.jobTitle} • {handoff.companyName}
                      </p>
                    </div>
                    <span
                      className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getOnboardingStatusBadge(
                        handoff.status,
                      )}`}
                    >
                      {formatEnumLabel(handoff.status)}
                    </span>
                  </div>
                  <p className="mt-2 flex items-center gap-1.5 text-xs text-slate-600">
                    <Calendar className="h-3.5 w-3.5 text-indigo-500" />
                    Target start: {formatDate(handoff.targetStartDate)}
                  </p>
                </button>
              ))}
            </div>

            {selected && (
              <div className="space-y-6 lg:col-span-2">
                <form
                  onSubmit={handleSaveMeta}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <h2 className="text-lg font-bold text-slate-900">
                        {selected.candidateName} — {selected.jobTitle}
                      </h2>
                      <p className="text-xs text-slate-500">
                        {selected.candidateEmail} • Created {formatDateTime(selected.createdAt)}
                      </p>
                    </div>
                    <span
                      className={`rounded-full border px-3 py-1 text-xs font-semibold ${getOnboardingStatusBadge(
                        selected.status,
                      )}`}
                    >
                      {formatEnumLabel(selected.status)}
                    </span>
                  </div>

                  <div className="mt-4 grid gap-4 sm:grid-cols-2">
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Target Start Date
                      </label>
                      <input
                        type="date"
                        required
                        value={metaForm.targetStartDate}
                        onChange={(e) =>
                          setMetaForm((p) => ({ ...p, targetStartDate: e.target.value }))
                        }
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-slate-700">
                        Handoff Coordinator
                      </label>
                      <select
                        value={metaForm.handoffOwnerUserId}
                        onChange={(e) =>
                          setMetaForm((p) => ({ ...p, handoffOwnerUserId: e.target.value }))
                        }
                        className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        <option value="">Unassigned</option>
                        {staffOptions.map((st) => (
                          <option key={st.id} value={st.id}>
                            {st.fullName} ({st.role})
                          </option>
                        ))}
                      </select>
                    </div>
                    <div className="sm:col-span-2">
                      <label className="block text-xs font-medium text-slate-700">
                        Candidate Welcome Message (visible to candidate)
                      </label>
                      <textarea
                        rows={2}
                        value={metaForm.candidateWelcomeMessage}
                        onChange={(e) =>
                          setMetaForm((p) => ({ ...p, candidateWelcomeMessage: e.target.value }))
                        }
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                    <div className="sm:col-span-2">
                      <label className="flex items-center gap-1.5 text-xs font-medium text-slate-700">
                        <Lock className="h-3.5 w-3.5 text-amber-600" />
                        Internal Handoff Notes (staff only)
                      </label>
                      <textarea
                        rows={2}
                        value={metaForm.summaryNotes}
                        onChange={(e) =>
                          setMetaForm((p) => ({ ...p, summaryNotes: e.target.value }))
                        }
                        placeholder="Internal team notes, laptop preferences, buddy assignment..."
                        className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                      />
                    </div>
                  </div>

                  <div className="mt-4 flex justify-end">
                    <button
                      type="submit"
                      disabled={savingMeta}
                      className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-60"
                    >
                      {savingMeta ? (
                        <Loader2 className="h-4 w-4 animate-spin" />
                      ) : (
                        <Save className="h-4 w-4" />
                      )}
                      Save Handoff Details
                    </button>
                  </div>
                </form>

                {/* Checklist Tasks */}
                <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                  <h3 className="text-base font-semibold text-slate-900">
                    Onboarding Checklist Tasks ({selected.tasks?.length || 0})
                  </h3>
                  <div className="mt-4 space-y-3">
                    {selected.tasks?.map((task) => (
                      <div
                        key={task.id}
                        className="flex flex-col justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 p-4 sm:flex-row sm:items-center"
                      >
                        <div>
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="text-sm font-semibold text-slate-900">{task.title}</p>
                            <span
                              className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${getOnboardingStatusBadge(
                                task.status,
                              )}`}
                            >
                              {formatEnumLabel(task.status)}
                            </span>
                            <span className="rounded-full bg-slate-200/70 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                              {task.candidateVisible ? 'Candidate Visible' : 'Staff Only'}
                            </span>
                          </div>
                          {task.description && (
                            <p className="mt-1 text-xs text-slate-600">{task.description}</p>
                          )}
                          <p className="mt-1.5 text-[11px] text-slate-500">
                            Owner: <strong>{task.ownerName || task.ownerLabel}</strong>
                            {task.dueDate ? ` • Due ${formatDate(task.dueDate)}` : ''}
                            {task.completedAt
                              ? ` • Completed ${formatDateTime(task.completedAt)}`
                              : ''}
                          </p>
                        </div>

                        <select
                          value={task.status}
                          onChange={(e) => handleTaskStatusChange(task, e.target.value)}
                          className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-800"
                        >
                          <option value="PENDING">Pending</option>
                          <option value="IN_PROGRESS">In Progress</option>
                          <option value="COMPLETED">Completed</option>
                          <option value="SKIPPED">Skipped</option>
                        </select>
                      </div>
                    ))}
                  </div>

                  {/* Add Custom Task */}
                  <form
                    onSubmit={handleAddTask}
                    className="mt-6 rounded-xl border border-dashed border-slate-300 bg-slate-50/60 p-4"
                  >
                    <h4 className="text-sm font-semibold text-slate-800">Add Onboarding Task</h4>
                    <div className="mt-3 grid gap-3 sm:grid-cols-2">
                      <input
                        type="text"
                        required
                        placeholder="Task title (e.g., Assign engineering mentor)"
                        value={newTask.title}
                        onChange={(e) => setNewTask((p) => ({ ...p, title: e.target.value }))}
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm sm:col-span-2"
                      />
                      <input
                        type="text"
                        placeholder="Optional description"
                        value={newTask.description}
                        onChange={(e) =>
                          setNewTask((p) => ({ ...p, description: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm sm:col-span-2"
                      />
                      <input
                        type="text"
                        placeholder="Owner role label (e.g., Recruiter, Hiring Team)"
                        value={newTask.ownerLabel}
                        onChange={(e) =>
                          setNewTask((p) => ({ ...p, ownerLabel: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                      <input
                        type="date"
                        value={newTask.dueDate}
                        onChange={(e) => setNewTask((p) => ({ ...p, dueDate: e.target.value }))}
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      />
                      <select
                        value={newTask.ownerUserId}
                        onChange={(e) =>
                          setNewTask((p) => ({ ...p, ownerUserId: e.target.value }))
                        }
                        className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                      >
                        <option value="">Optional staff assignee</option>
                        {staffOptions.map((st) => (
                          <option key={st.id} value={st.id}>
                            {st.fullName}
                          </option>
                        ))}
                      </select>
                      <label className="flex items-center gap-2 text-xs font-medium text-slate-700">
                        <input
                          type="checkbox"
                          checked={newTask.candidateVisible}
                          onChange={(e) =>
                            setNewTask((p) => ({ ...p, candidateVisible: e.target.checked }))
                          }
                          className="rounded border-slate-300 text-indigo-600"
                        />
                        Visible to candidate
                      </label>
                    </div>
                    <div className="mt-3 flex justify-end">
                      <button
                        type="submit"
                        disabled={addingTask || !newTask.title.trim()}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                      >
                        {addingTask ? (
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                        ) : (
                          <Plus className="h-3.5 w-3.5" />
                        )}
                        Add Task
                      </button>
                    </div>
                  </form>
                </div>
              </div>
            )}
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
