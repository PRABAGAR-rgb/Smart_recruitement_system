import {
  AlertCircle,
  ArrowDown,
  ArrowUp,
  CheckCircle2,
  Loader2,
  Lock,
  Plus,
  Save,
  Settings,
  ShieldCheck,
  Trash2,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { profileApi } from '../../api/profileApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, formatEnumLabel } from '../../utils/formatters';

const ALL_INTERVIEW_TYPES = ['ONLINE', 'ONSITE', 'PHONE'];

export default function AdminSettingsPage() {
  const [pipelineStages, setPipelineStages] = useState([]);
  const [newStage, setNewStage] = useState('');
  const [enabledInterviewTypes, setEnabledInterviewTypes] = useState([]);
  const [templates, setTemplates] = useState([]);
  const [protectedStages, setProtectedStages] = useState([]);
  const [inUseStages, setInUseStages] = useState([]);
  const [inUseInterviewTypes, setInUseInterviewTypes] = useState([]);
  const [meta, setMeta] = useState({ lastUpdatedAt: null, lastUpdatedBy: null });

  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadSettings = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await profileApi.getSettings();
      const data = res?.data;
      if (data) {
        setPipelineStages(data.pipelineStages || []);
        setEnabledInterviewTypes(data.enabledInterviewTypes || []);
        setTemplates(data.onboardingTaskTemplates || []);
        setProtectedStages(data.coreProtectedStages || []);
        setInUseStages(data.inUseStages || []);
        setInUseInterviewTypes(data.inUseInterviewTypes || []);
        setMeta({ lastUpdatedAt: data.lastUpdatedAt, lastUpdatedBy: data.lastUpdatedBy });
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to load recruitment settings.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSettings();
  }, [loadSettings]);

  const handleAddStage = () => {
    const clean = newStage.trim().toUpperCase().replace(/\s+/g, '_');
    if (!clean) return;
    if (!/^[A-Z][A-Z0-9_]{1,39}$/.test(clean)) {
      setError('Stage names must use 2-40 uppercase letters, digits, or underscores.');
      return;
    }
    if (pipelineStages.includes(clean)) {
      setError(`Stage "${clean}" already exists.`);
      return;
    }
    setError('');
    setPipelineStages((prev) => [...prev, clean]);
    setNewStage('');
  };

  const moveStage = (index, delta) => {
    const target = index + delta;
    if (target < 0 || target >= pipelineStages.length) return;
    setPipelineStages((prev) => {
      const copy = [...prev];
      const [item] = copy.splice(index, 1);
      copy.splice(target, 0, item);
      return copy;
    });
  };

  const removeStage = (stage) => {
    if (protectedStages.includes(stage) || inUseStages.includes(stage)) return;
    setPipelineStages((prev) => prev.filter((s) => s !== stage));
  };

  const toggleInterviewType = (type) => {
    setEnabledInterviewTypes((prev) => {
      if (prev.includes(type)) {
        if (prev.length === 1 || inUseInterviewTypes.includes(type)) return prev;
        return prev.filter((t) => t !== type);
      }
      return [...prev, type];
    });
  };

  const updateTemplate = (idx, field, value) => {
    setTemplates((prev) =>
      prev.map((item, i) => (i === idx ? { ...item, [field]: value } : item))
    );
  };

  const addTemplate = () => {
    setTemplates((prev) => [
      ...prev,
      {
        title: '',
        description: '',
        ownerLabel: 'Recruiter',
        dueOffsetDays: 3,
        candidateVisible: true,
      },
    ]);
  };

  const removeTemplate = (idx) => {
    if (templates.length <= 1) return;
    setTemplates((prev) => prev.filter((_, i) => i !== idx));
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!window.confirm('Apply these system-wide recruitment settings for all users?')) {
      return;
    }
    setError('');
    setNotice('');
    setSaving(true);
    try {
      const res = await profileApi.updateSettings({
        pipelineStages,
        enabledInterviewTypes,
        onboardingTaskTemplates: templates.map((t) => ({
          ...t,
          dueOffsetDays: Number(t.dueOffsetDays || 0),
        })),
      });
      const data = res?.data;
      if (data) {
        setPipelineStages(data.pipelineStages || []);
        setEnabledInterviewTypes(data.enabledInterviewTypes || []);
        setTemplates(data.onboardingTaskTemplates || []);
        setMeta({ lastUpdatedAt: data.lastUpdatedAt, lastUpdatedBy: data.lastUpdatedBy });
      }
      setNotice('System recruitment settings saved and recorded in audit history.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to save recruitment settings.').message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-end">
          <div>
            <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-100 px-3 py-1 text-xs font-semibold text-amber-800">
              <Settings className="h-3.5 w-3.5" />
              System-Wide Administration
            </span>
            <h1 className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
              Configurable Recruitment Settings
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Configure application stages, enabled interview formats, and default onboarding
              templates safely without breaking active records.
            </p>
          </div>
          {meta.lastUpdatedAt && (
            <p className="text-xs text-slate-500">
              Last updated {formatDateTime(meta.lastUpdatedAt)}
              {meta.lastUpdatedBy ? ` by ${meta.lastUpdatedBy}` : ''}
            </p>
          )}
        </div>

        {(error || notice) && (
          <div className="mt-5 space-y-2">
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
          <div className="mt-12 flex items-center justify-center gap-2 text-slate-600">
            <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
            <span>Loading recruitment settings...</span>
          </div>
        ) : (
          <form onSubmit={handleSave} className="mt-8 space-y-8">
            {/* Pipeline Stages */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-semibold text-slate-900">Application Pipeline Stages</h2>
              <p className="mt-1 text-xs text-slate-500">
                Core stages (APPLIED, INTERVIEW, OFFER, HIRED, REJECTED) and stages assigned to
                existing applications are protected from removal.
              </p>

              <div className="mt-4 space-y-2">
                {pipelineStages.map((stage, idx) => {
                  const locked = protectedStages.includes(stage) || inUseStages.includes(stage);
                  return (
                    <div
                      key={stage}
                      className="flex items-center justify-between gap-3 rounded-xl border border-slate-200 bg-slate-50/70 px-4 py-2.5"
                    >
                      <div className="flex items-center gap-2.5">
                        <span className="text-xs font-semibold text-slate-400">#{idx + 1}</span>
                        <span className="font-mono text-sm font-semibold text-slate-800">{stage}</span>
                        {protectedStages.includes(stage) && (
                          <span className="inline-flex items-center gap-1 rounded-full bg-slate-200/80 px-2 py-0.5 text-[11px] font-medium text-slate-700">
                            <Lock className="h-3 w-3" />
                            Core
                          </span>
                        )}
                        {inUseStages.includes(stage) && !protectedStages.includes(stage) && (
                          <span className="rounded-full bg-indigo-50 px-2 py-0.5 text-[11px] font-medium text-indigo-700">
                            In use
                          </span>
                        )}
                      </div>

                      <div className="flex items-center gap-1.5">
                        <button
                          type="button"
                          onClick={() => moveStage(idx, -1)}
                          disabled={idx === 0}
                          className="rounded-lg border border-slate-200 bg-white p-1.5 text-slate-600 hover:bg-slate-50 disabled:opacity-40"
                          title="Move up"
                        >
                          <ArrowUp className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => moveStage(idx, 1)}
                          disabled={idx === pipelineStages.length - 1}
                          className="rounded-lg border border-slate-200 bg-white p-1.5 text-slate-600 hover:bg-slate-50 disabled:opacity-40"
                          title="Move down"
                        >
                          <ArrowDown className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => removeStage(stage)}
                          disabled={locked}
                          className="rounded-lg border border-rose-200 bg-rose-50 p-1.5 text-rose-700 hover:bg-rose-100 disabled:cursor-not-allowed disabled:opacity-40"
                          title={locked ? 'Protected or in use' : 'Remove stage'}
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="mt-4 flex gap-2">
                <input
                  type="text"
                  value={newStage}
                  onChange={(e) => setNewStage(e.target.value)}
                  placeholder="Add custom stage (e.g. TECHNICAL_REVIEW)"
                  className="flex-1 rounded-xl border border-slate-300 px-3.5 py-2 text-sm uppercase"
                />
                <button
                  type="button"
                  onClick={handleAddStage}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2 text-sm font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <Plus className="h-4 w-4" />
                  Add Stage
                </button>
              </div>
            </section>

            {/* Enabled Interview Types */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <h2 className="text-base font-semibold text-slate-900">Allowed Interview Formats</h2>
              <p className="mt-1 text-xs text-slate-500">
                Formats actively used by scheduled or rescheduled interviews cannot be disabled.
              </p>

              <div className="mt-4 grid gap-3 sm:grid-cols-3">
                {ALL_INTERVIEW_TYPES.map((type) => {
                  const enabled = enabledInterviewTypes.includes(type);
                  const locked = inUseInterviewTypes.includes(type) || (enabled && enabledInterviewTypes.length === 1);
                  return (
                    <label
                      key={type}
                      className={`flex cursor-pointer items-center justify-between rounded-xl border p-4 ${
                        enabled
                          ? 'border-indigo-300 bg-indigo-50/40'
                          : 'border-slate-200 bg-slate-50'
                      }`}
                    >
                      <div>
                        <p className="text-sm font-semibold text-slate-900">
                          {formatEnumLabel(type)}
                        </p>
                        <p className="text-xs text-slate-500">
                          {inUseInterviewTypes.includes(type)
                            ? 'In use by active interviews'
                            : enabled
                              ? 'Enabled for scheduling'
                              : 'Disabled'}
                        </p>
                      </div>
                      <input
                        type="checkbox"
                        checked={enabled}
                        disabled={enabled && locked}
                        onChange={() => toggleInterviewType(type)}
                        className="h-4 w-4 rounded border-slate-300 text-indigo-600"
                      />
                    </label>
                  );
                })}
              </div>
            </section>

            {/* Onboarding Task Templates */}
            <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="text-base font-semibold text-slate-900">
                    Default Onboarding Task Templates
                  </h2>
                  <p className="mt-1 text-xs text-slate-500">
                    Applied automatically when a candidate accepts an offer. Restricted to
                    non-sensitive readiness tasks.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={addTemplate}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <Plus className="h-3.5 w-3.5" />
                  Add Template
                </button>
              </div>

              <div className="mt-3 flex items-center gap-2 rounded-xl border border-sky-200 bg-sky-50 px-3.5 py-2 text-xs text-sky-900">
                <ShieldCheck className="h-4 w-4 shrink-0 text-sky-600" />
                <span>
                  Validation prevents adding templates requesting SSN, bank account, routing, or
                  tax form numbers.
                </span>
              </div>

              <div className="mt-4 space-y-4">
                {templates.map((tpl, idx) => (
                  <div
                    key={idx}
                    className="rounded-xl border border-slate-200 bg-slate-50/60 p-4"
                  >
                    <div className="grid gap-3 sm:grid-cols-12">
                      <div className="sm:col-span-5">
                        <label className="block text-xs font-medium text-slate-700">Title</label>
                        <input
                          type="text"
                          required
                          value={tpl.title}
                          onChange={(e) => updateTemplate(idx, 'title', e.target.value)}
                          className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                        />
                      </div>
                      <div className="sm:col-span-3">
                        <label className="block text-xs font-medium text-slate-700">
                          Owner Label
                        </label>
                        <input
                          type="text"
                          required
                          value={tpl.ownerLabel}
                          onChange={(e) => updateTemplate(idx, 'ownerLabel', e.target.value)}
                          className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                        />
                      </div>
                      <div className="sm:col-span-2">
                        <label className="block text-xs font-medium text-slate-700">
                          Days Before Start
                        </label>
                        <input
                          type="number"
                          min={0}
                          max={365}
                          required
                          value={tpl.dueOffsetDays}
                          onChange={(e) => updateTemplate(idx, 'dueOffsetDays', e.target.value)}
                          className="mt-1 w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-sm"
                        />
                      </div>
                      <div className="flex items-end justify-between gap-2 sm:col-span-2">
                        <label className="flex items-center gap-1.5 pb-1.5 text-xs font-medium text-slate-700">
                          <input
                            type="checkbox"
                            checked={Boolean(tpl.candidateVisible)}
                            onChange={(e) =>
                              updateTemplate(idx, 'candidateVisible', e.target.checked)
                            }
                            className="rounded border-slate-300 text-indigo-600"
                          />
                          Candidate sees
                        </label>
                        <button
                          type="button"
                          onClick={() => removeTemplate(idx)}
                          disabled={templates.length <= 1}
                          className="rounded-lg border border-rose-200 bg-rose-50 p-1.5 text-rose-700 hover:bg-rose-100 disabled:opacity-40"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                      <div className="sm:col-span-12">
                        <input
                          type="text"
                          placeholder="Optional task description"
                          value={tpl.description || ''}
                          onChange={(e) => updateTemplate(idx, 'description', e.target.value)}
                          className="w-full rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs"
                        />
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </section>

            <div className="flex justify-end">
              <button
                type="submit"
                disabled={saving}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
                Save System Settings
              </button>
            </div>
          </form>
        )}
      </main>

      <Footer />
    </div>
  );
}
