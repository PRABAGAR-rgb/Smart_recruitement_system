import { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Briefcase,
  Check,
  CheckCircle2,
  Eye,
  FileText,
  Loader2,
  Plus,
  Send,
  Settings2,
  Trash2,
  X,
} from 'lucide-react';
import CompanyJobPreviewContent from '../company/CompanyJobPreviewContent';

const STEPS = [
  { id: 1, key: 'details', title: 'Job Details', subtitle: 'Title, logistics, headcount & pay', icon: Briefcase },
  { id: 2, key: 'description', title: 'Role Description', subtitle: 'Summary, skills, qualifications & benefits', icon: FileText },
  { id: 3, key: 'settings', title: 'Application Settings', subtitle: 'Questions, documents, dates & team', icon: Settings2 },
];

const EXPERIENCE_LEVELS = [
  'Entry Level',
  'Junior (1-2 yrs)',
  'Mid-Level (3-5 yrs)',
  'Senior (5+ yrs)',
  'Lead / Staff',
  'Principal / Architect',
  'Executive',
];

const CURRENCIES = ['USD', 'INR', 'EUR', 'GBP', 'CAD', 'AUD', 'SGD'];

const FIELD_STEP_MAP = {
  recruiterId: 1,
  title: 1,
  department: 1,
  location: 1,
  hiringManager: 1,
  workMode: 1,
  employmentType: 1,
  headcount: 1,
  currency: 1,
  minSalary: 1,
  maxSalary: 1,
  salaryPeriod: 1,
  description: 2,
  responsibilities: 2,
  requiredSkills: 2,
  preferredSkills: 2,
  qualifications: 2,
  experienceLevel: 2,
  minExperience: 2,
  maxExperience: 2,
  benefits: 2,
  openingDate: 3,
  applicationDeadline: 3,
  requiredDocuments: 3,
  screeningQuestions: 3,
};

const DEFAULT_DOCUMENT_OPTIONS = [
  'Resume (PDF)',
  'Cover Letter',
  'Portfolio / Work Sample',
  'Academic Transcripts',
  'Certifications',
];

export function buildGuidedJobFormState(initialJob = null, defaultRecruiterId = '') {
  return {
    title: initialJob?.title || '',
    department: initialJob?.department || '',
    location: initialJob?.location || '',
    workMode: initialJob?.workMode || 'ONSITE',
    employmentType: initialJob?.employmentType || 'FULL_TIME',
    headcount: initialJob?.vacancies ?? 1,
    hiringManager: initialJob?.hiringManager || '',
    minSalary: initialJob?.minSalary ?? '',
    maxSalary: initialJob?.maxSalary ?? '',
    currency: initialJob?.currency || 'USD',
    salaryPeriod: initialJob?.salaryPeriod || 'ANNUAL',
    salaryNegotiable: Boolean(initialJob?.salaryNegotiable),
    recruiterId: initialJob?.recruiterId ? String(initialJob.recruiterId) : defaultRecruiterId,

    description: initialJob?.description || '',
    responsibilities: initialJob?.responsibilities || '',
    requiredSkills: initialJob?.requiredSkills || [],
    preferredSkills: initialJob?.preferredSkills || [],
    qualifications: initialJob?.qualifications || initialJob?.educationalQualification || '',
    experienceLevel: initialJob?.experienceLevel || '',
    minExperience: initialJob?.minExperience ?? 0,
    maxExperience: initialJob?.maxExperience ?? '',
    benefits: initialJob?.benefits || '',

    screeningQuestions: initialJob?.screeningQuestions || [],
    requiredDocuments: initialJob?.requiredDocuments || ['Resume (PDF)'],
    openingDate: initialJob?.openingDate || '',
    applicationDeadline: initialJob?.applicationDeadline || '',
    assignedRecruiterIds: initialJob?.assignedRecruiterIds || [],
    assignedInterviewerIds: initialJob?.assignedInterviewerIds || [],
  };
}

function SkillChipsInput({ id, label, hint, skills, onChange, tone = 'indigo' }) {
  const [draft, setDraft] = useState('');
  const [chipError, setChipError] = useState('');

  const addDraft = () => {
    setChipError('');
    const tokens = draft
      .split(',')
      .map((t) => t.trim())
      .filter(Boolean);
    if (tokens.length === 0) return;
    const tooLong = tokens.find((t) => t.length > 80);
    if (tooLong) {
      setChipError('Each skill name must not exceed 80 characters. Use commas to separate skills.');
      return;
    }
    const seen = new Set(skills.map((s) => s.toLowerCase()));
    const next = [...skills];
    tokens.forEach((token) => {
      if (!seen.has(token.toLowerCase())) {
        seen.add(token.toLowerCase());
        next.push(token);
      }
    });
    onChange(next);
    setDraft('');
  };

  const pillClass =
    tone === 'indigo'
      ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
      : 'border-slate-200 bg-slate-100 text-slate-700';

  return (
    <div>
      <label htmlFor={id} className="block text-xs font-semibold text-slate-700">
        {label}
      </label>
      {hint && <p className="mt-0.5 text-xs text-slate-500">{hint}</p>}
      <div className="mt-1.5 flex gap-2">
        <input
          id={id}
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ',') {
              e.preventDefault();
              addDraft();
            }
          }}
          placeholder="Type a skill and press Enter or comma..."
          className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-100"
        />
        <button
          type="button"
          onClick={addDraft}
          className="inline-flex shrink-0 items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <Plus className="h-3.5 w-3.5" />
          Add
        </button>
      </div>
      {chipError && <p className="mt-1 text-xs font-medium text-rose-600">{chipError}</p>}
      {skills.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {skills.map((skill) => (
            <span
              key={skill}
              className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-semibold ${pillClass}`}
            >
              {skill}
              <button
                type="button"
                onClick={() => onChange(skills.filter((s) => s !== skill))}
                aria-label={`Remove ${skill}`}
                className="rounded-full p-0.5 hover:bg-black/10"
              >
                <X className="h-3 w-3" />
              </button>
            </span>
          ))}
        </div>
      )}
    </div>
  );
}

export default function RecruiterJobFormModal({
  open,
  editingJob = null,
  companyName = '',
  canPickOwnerRecruiter = false,
  teamOptions = { recruiters: [], interviewers: [] },
  saving = false,
  serverError = '',
  serverFieldErrors = {},
  onClose,
  onSave,
}) {
  const [step, setStep] = useState(1);
  const [previewMode, setPreviewMode] = useState(false);
  const [validationError, setValidationError] = useState('');
  const [questionDraft, setQuestionDraft] = useState('');
  const [customDocDraft, setCustomDocDraft] = useState('');

  const defaultRecruiterId = teamOptions.recruiters?.[0]?.recruiterId
    ? String(teamOptions.recruiters[0].recruiterId)
    : '';

  const [form, setForm] = useState(() =>
    buildGuidedJobFormState(editingJob, defaultRecruiterId)
  );

  useEffect(() => {
    if (open) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('');
      setQuestionDraft('');
      setCustomDocDraft('');
      setForm(buildGuidedJobFormState(editingJob, defaultRecruiterId));
    }
  }, [open, editingJob, defaultRecruiterId]);

  const previewJobModel = useMemo(
    () => ({
      id: editingJob?.id || 0,
      title: form.title.trim() || 'Untitled Job Opening',
      description: form.description.trim() || 'Role summary will appear here.',
      responsibilities: form.responsibilities.trim() || null,
      benefits: form.benefits.trim() || null,
      qualifications: form.qualifications.trim() || null,
      department: form.department.trim() || null,
      location: form.location.trim() || (form.workMode === 'REMOTE' ? 'Remote' : 'Location TBD'),
      employmentType: form.employmentType,
      workMode: form.workMode,
      minSalary: form.minSalary !== '' ? Number(form.minSalary) : null,
      maxSalary: form.maxSalary !== '' ? Number(form.maxSalary) : null,
      currency: form.currency,
      salaryPeriod: form.salaryPeriod,
      salaryNegotiable: form.salaryNegotiable,
      experienceLevel: form.experienceLevel || null,
      minExperience: Number(form.minExperience || 0),
      maxExperience: form.maxExperience !== '' ? Number(form.maxExperience) : null,
      vacancies: Number(form.headcount || 1),
      hiringManager: form.hiringManager.trim() || null,
      requiredSkills: form.requiredSkills,
      preferredSkills: form.preferredSkills,
      screeningQuestions: form.screeningQuestions,
      requiredDocuments: form.requiredDocuments,
      openingDate: form.openingDate || null,
      applicationDeadline: form.applicationDeadline || null,
      status: editingJob?.status || 'DRAFT',
      company: editingJob?.company || (companyName ? { name: companyName } : null),
      publishedAt: editingJob?.publishedAt || null,
    }),
    [editingJob, form, companyName]
  );

  if (!open) return null;

  const setField = (key, value) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const toggleDocument = (docName) => {
    setForm((prev) => {
      const exists = prev.requiredDocuments.includes(docName);
      return {
        ...prev,
        requiredDocuments: exists
          ? prev.requiredDocuments.filter((d) => d !== docName)
          : [...prev.requiredDocuments, docName],
      };
    });
  };

  const addCustomDocument = () => {
    const trimmed = customDocDraft.trim();
    if (!trimmed) return;
    if (!form.requiredDocuments.some((d) => d.toLowerCase() === trimmed.toLowerCase())) {
      setField('requiredDocuments', [...form.requiredDocuments, trimmed]);
    }
    setCustomDocDraft('');
  };

  const addQuestion = () => {
    const trimmed = questionDraft.trim();
    if (!trimmed) return;
    setField('screeningQuestions', [...form.screeningQuestions, trimmed]);
    setQuestionDraft('');
  };

  const toggleTeamMember = (fieldKey, id) => {
    setForm((prev) => {
      const exists = prev[fieldKey].includes(id);
      return {
        ...prev,
        [fieldKey]: exists ? prev[fieldKey].filter((v) => v !== id) : [...prev[fieldKey], id],
      };
    });
  };

  const validateAndBuildPayload = (intent = 'draft') => {
    setValidationError('');
    const title = form.title.trim();
    const location = form.location.trim();
    const description = form.description.trim();

    if (title.length < 3 || title.length > 160) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Job title is required (3 to 160 characters).');
      return null;
    }
    if (!location) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Job location is required.');
      return null;
    }
    if (location.length > 150) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Location must not exceed 150 characters.');
      return null;
    }
    if (form.department.trim().length > 100) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Department must not exceed 100 characters.');
      return null;
    }
    if (form.hiringManager.trim().length > 150) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Hiring manager name must not exceed 150 characters.');
      return null;
    }
    const headcount = Number(form.headcount || 0);
    if (Number.isNaN(headcount) || headcount < 1 || headcount > 1000) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Headcount must be between 1 and 1000.');
      return null;
    }
    if (canPickOwnerRecruiter && !editingJob && !form.recruiterId) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Please select a recruiter owner for this job opening.');
      return null;
    }

    const minSalary = form.minSalary === '' ? null : Number(form.minSalary);
    const maxSalary = form.maxSalary === '' ? null : Number(form.maxSalary);
    if (minSalary !== null && (Number.isNaN(minSalary) || minSalary < 0)) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Minimum salary cannot be negative.');
      return null;
    }
    if (maxSalary !== null && (Number.isNaN(maxSalary) || maxSalary < 0)) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Maximum salary cannot be negative.');
      return null;
    }
    if (minSalary !== null && maxSalary !== null && minSalary > maxSalary) {
      setStep(1);
      setPreviewMode(false);
      setValidationError('Minimum salary cannot exceed maximum salary.');
      return null;
    }

    if (description.length < 10) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Role summary / description must be at least 10 characters.');
      return null;
    }
    if (description.length > 10000) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Job description must not exceed 10,000 characters.');
      return null;
    }
    if (form.responsibilities.trim().length > 10000) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Responsibilities must not exceed 10,000 characters.');
      return null;
    }
    if (form.qualifications.trim().length > 5000) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Qualifications must not exceed 5,000 characters.');
      return null;
    }
    if (form.benefits.trim().length > 5000) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Benefits must not exceed 5,000 characters.');
      return null;
    }
    if (form.requiredSkills.some((s) => s.length > 80) || form.preferredSkills.some((s) => s.length > 80)) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Each skill name must not exceed 80 characters.');
      return null;
    }
    const minExperience = form.minExperience === '' ? 0 : Number(form.minExperience);
    const maxExperience = form.maxExperience === '' ? null : Number(form.maxExperience);
    if (Number.isNaN(minExperience) || minExperience < 0 || minExperience > 60) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Minimum experience must be between 0 and 60 years.');
      return null;
    }
    if (
      maxExperience !== null &&
      (Number.isNaN(maxExperience) || maxExperience < minExperience || maxExperience > 60)
    ) {
      setStep(2);
      setPreviewMode(false);
      setValidationError('Maximum experience must be greater than or equal to minimum experience.');
      return null;
    }

    if (form.requiredDocuments.some((d) => d.length > 120)) {
      setStep(3);
      setPreviewMode(false);
      setValidationError('Each required document name must not exceed 120 characters.');
      return null;
    }
    if (form.screeningQuestions.some((q) => q.length > 500)) {
      setStep(3);
      setPreviewMode(false);
      setValidationError('Each screening question must not exceed 500 characters.');
      return null;
    }
    if (form.openingDate && form.applicationDeadline && form.applicationDeadline <= form.openingDate) {
      setStep(3);
      setPreviewMode(false);
      setValidationError('Application closing date must be strictly after the opening date.');
      return null;
    }
    if (intent === 'publish' && form.applicationDeadline) {
      const todayIso = new Date().toISOString().slice(0, 10);
      if (form.applicationDeadline < todayIso) {
        setStep(3);
        setPreviewMode(false);
        setValidationError('Closing date cannot be in the past when publishing a job opening.');
        return null;
      }
    }

    return {
      title,
      description,
      department: form.department.trim() || null,
      location,
      employmentType: form.employmentType,
      workMode: form.workMode,
      minSalary,
      maxSalary,
      minExperience,
      requiredSkills: form.requiredSkills,
      applicationDeadline: form.applicationDeadline || null,
      publishImmediately: intent === 'publish',
      recruiterId: canPickOwnerRecruiter && !editingJob && form.recruiterId ? Number(form.recruiterId) : null,
      responsibilities: form.responsibilities.trim() || null,
      benefits: form.benefits.trim() || null,
      qualifications: form.qualifications.trim() || null,
      experienceLevel: form.experienceLevel || null,
      maxExperience,
      preferredSkills: form.preferredSkills,
      headcount,
      hiringManager: form.hiringManager.trim() || null,
      currency: form.currency,
      salaryPeriod: form.salaryPeriod,
      salaryNegotiable: form.salaryNegotiable,
      openingDate: form.openingDate || null,
      screeningQuestions: form.screeningQuestions,
      requiredDocuments: form.requiredDocuments,
      assignedRecruiterIds: form.assignedRecruiterIds,
      assignedInterviewerIds: form.assignedInterviewerIds,
      submitForApproval: intent === 'approval',
    };
  };

  const handleAction = (intent) => {
    const payload = validateAndBuildPayload(intent);
    if (!payload) return;
    onSave(payload, intent);
  };

  const handleOpenPreview = () => {
    setValidationError('');
    setPreviewMode(true);
  };

  const allDocOptions = Array.from(
    new Set([...DEFAULT_DOCUMENT_OPTIONS, ...(form.requiredDocuments || [])])
  );

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/55 p-3 sm:p-5"
      role="dialog"
      aria-modal="true"
      aria-labelledby="guided-job-modal-title"
    >
      <div className="flex max-h-[92vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl">
        {/* Modal Header */}
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div>
            <h2 id="guided-job-modal-title" className="text-lg font-bold text-slate-900">
              {previewMode
                ? 'Candidate-Facing Listing Preview'
                : editingJob
                  ? 'Edit Job Opening'
                  : 'New Job Opening'}
            </h2>
            <p className="text-xs text-slate-500">
              {previewMode
                ? 'Review how candidates will see this role before saving or publishing.'
                : 'Complete the three guided sections to draft, submit for approval, or publish.'}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close job form"
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Stepper Bar */}
        {!previewMode && (
          <nav
            aria-label="Job form sections"
            className="grid grid-cols-1 gap-2 border-b border-slate-100 bg-slate-50 px-6 py-3 sm:grid-cols-3"
          >
            {STEPS.map((item) => {
              const Icon = item.icon;
              const active = step === item.id;
              const completed = step > item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  aria-current={active ? 'step' : undefined}
                  onClick={() => setStep(item.id)}
                  className={`flex items-center gap-3 rounded-xl border px-3.5 py-2.5 text-left transition ${
                    active
                      ? 'border-indigo-300 bg-white shadow-xs ring-2 ring-indigo-100'
                      : completed
                        ? 'border-emerald-200 bg-emerald-50/60 hover:bg-white'
                        : 'border-slate-200 bg-white/70 hover:bg-white'
                  }`}
                >
                  <span
                    className={`flex h-7 w-7 shrink-0 items-center justify-center rounded-lg text-xs font-bold ${
                      active
                        ? 'bg-indigo-600 text-white'
                        : completed
                          ? 'bg-emerald-600 text-white'
                          : 'bg-slate-100 text-slate-600'
                    }`}
                  >
                    {completed ? <Check className="h-4 w-4" /> : item.id}
                  </span>
                  <div className="min-w-0">
                    <div className="flex items-center gap-1.5 text-xs font-semibold text-slate-900">
                      <Icon className="h-3.5 w-3.5 text-indigo-600" />
                      <span className="truncate">{item.title}</span>
                    </div>
                    <p className="truncate text-[11px] text-slate-500">{item.subtitle}</p>
                  </div>
                </button>
              );
            })}
          </nav>
        )}

        {/* Body */}
        <div className="flex-1 overflow-y-auto px-6 py-5">
          {(validationError || serverError || Object.keys(serverFieldErrors || {}).length > 0) && (
            <div
              role="alert"
              className="mb-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-xs font-medium text-rose-700"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <div className="space-y-1">
                <span>{validationError || serverError}</span>
                {Object.keys(serverFieldErrors || {}).length > 0 && (
                  <ul className="list-disc pl-4 text-[11px] font-normal">
                    {Object.entries(serverFieldErrors).map(([field, msg]) => {
                      const targetStep = FIELD_STEP_MAP[field];
                      return (
                        <li key={field}>
                          <strong className="font-semibold">{field}</strong>: {msg}
                          {targetStep && targetStep !== step && (
                            <button
                              type="button"
                              onClick={() => {
                                setPreviewMode(false);
                                setStep(targetStep);
                              }}
                              className="ml-2 font-semibold underline hover:text-rose-900"
                            >
                              Go to Step {targetStep}
                            </button>
                          )}
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
            </div>
          )}

          {previewMode ? (
            <CompanyJobPreviewContent job={previewJobModel} showStatusBadge showInternalDetails={false} />
          ) : step === 1 ? (
            <div className="space-y-5">
              {canPickOwnerRecruiter && !editingJob && (
                <div>
                  <label htmlFor="job-owner" className="block text-xs font-semibold text-slate-700">
                    Assigned Recruiter Owner *
                  </label>
                  <select
                    id="job-owner"
                    value={form.recruiterId}
                    onChange={(e) => setField('recruiterId', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  >
                    <option value="">Select a recruiter...</option>
                    {teamOptions.recruiters.map((r) => (
                      <option key={r.recruiterId} value={r.recruiterId}>
                        {r.fullName} ({r.companyName || r.jobTitle || 'Recruiter'})
                      </option>
                    ))}
                  </select>
                </div>
              )}

              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="job-title" className="block text-xs font-semibold text-slate-700">
                    Job Title *
                  </label>
                  <input
                    id="job-title"
                    type="text"
                    maxLength={160}
                    value={form.title}
                    onChange={(e) => setField('title', e.target.value)}
                    placeholder="e.g. Senior Backend Engineer"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label htmlFor="job-dept" className="block text-xs font-semibold text-slate-700">
                    Department
                  </label>
                  <input
                    id="job-dept"
                    type="text"
                    maxLength={100}
                    value={form.department}
                    onChange={(e) => setField('department', e.target.value)}
                    placeholder="e.g. Engineering, People Operations"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label htmlFor="job-location" className="block text-xs font-semibold text-slate-700">
                    Location *
                  </label>
                  <input
                    id="job-location"
                    type="text"
                    maxLength={150}
                    value={form.location}
                    onChange={(e) => setField('location', e.target.value)}
                    placeholder="e.g. Bengaluru, India or Remote"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
                <div>
                  <label htmlFor="job-manager" className="block text-xs font-semibold text-slate-700">
                    Hiring Manager
                  </label>
                  <input
                    id="job-manager"
                    type="text"
                    maxLength={150}
                    value={form.hiringManager}
                    onChange={(e) => setField('hiringManager', e.target.value)}
                    placeholder="e.g. Ananya Rao (VP Engineering)"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                  />
                </div>
              </div>

              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label htmlFor="job-workmode" className="block text-xs font-semibold text-slate-700">
                    Work Mode *
                  </label>
                  <select
                    id="job-workmode"
                    value={form.workMode}
                    onChange={(e) => setField('workMode', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="ONSITE">Onsite</option>
                    <option value="REMOTE">Remote</option>
                    <option value="HYBRID">Hybrid</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="job-emptype" className="block text-xs font-semibold text-slate-700">
                    Employment Type *
                  </label>
                  <select
                    id="job-emptype"
                    value={form.employmentType}
                    onChange={(e) => setField('employmentType', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="FULL_TIME">Full Time</option>
                    <option value="PART_TIME">Part Time</option>
                    <option value="CONTRACT">Contract</option>
                    <option value="INTERNSHIP">Internship</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="job-headcount" className="block text-xs font-semibold text-slate-700">
                    Headcount *
                  </label>
                  <input
                    id="job-headcount"
                    type="number"
                    min="1"
                    max="1000"
                    value={form.headcount}
                    onChange={(e) => setField('headcount', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
              </div>

              <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                  Compensation &amp; Salary Range
                </p>
                <div className="mt-3 grid gap-3 sm:grid-cols-4">
                  <div>
                    <label htmlFor="job-currency" className="block text-xs font-medium text-slate-700">
                      Currency
                    </label>
                    <select
                      id="job-currency"
                      value={form.currency}
                      onChange={(e) => setField('currency', e.target.value)}
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                    >
                      {CURRENCIES.map((c) => (
                        <option key={c} value={c}>
                          {c}
                        </option>
                      ))}
                    </select>
                  </div>
                  <div>
                    <label htmlFor="job-min-salary" className="block text-xs font-medium text-slate-700">
                      Min Salary
                    </label>
                    <input
                      id="job-min-salary"
                      type="number"
                      min="0"
                      value={form.minSalary}
                      onChange={(e) => setField('minSalary', e.target.value)}
                      placeholder="60000"
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label htmlFor="job-max-salary" className="block text-xs font-medium text-slate-700">
                      Max Salary
                    </label>
                    <input
                      id="job-max-salary"
                      type="number"
                      min="0"
                      value={form.maxSalary}
                      onChange={(e) => setField('maxSalary', e.target.value)}
                      placeholder="95000"
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                    />
                  </div>
                  <div>
                    <label htmlFor="job-sal-period" className="block text-xs font-medium text-slate-700">
                      Pay Period
                    </label>
                    <select
                      id="job-sal-period"
                      value={form.salaryPeriod}
                      onChange={(e) => setField('salaryPeriod', e.target.value)}
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm"
                    >
                      <option value="ANNUAL">Annual</option>
                      <option value="MONTHLY">Monthly</option>
                      <option value="HOURLY">Hourly</option>
                    </select>
                  </div>
                </div>
                <label className="mt-3 inline-flex items-center gap-2 text-xs font-medium text-slate-700">
                  <input
                    type="checkbox"
                    checked={form.salaryNegotiable}
                    onChange={(e) => setField('salaryNegotiable', e.target.checked)}
                    className="rounded border-slate-300 text-indigo-600"
                  />
                  Mark compensation range as negotiable
                </label>
              </div>
            </div>
          ) : step === 2 ? (
            <div className="space-y-4">
              <div>
                <label htmlFor="job-summary" className="block text-xs font-semibold text-slate-700">
                  Role Summary *
                </label>
                <textarea
                  id="job-summary"
                  rows={4}
                  value={form.description}
                  onChange={(e) => setField('description', e.target.value)}
                  placeholder="Summarize the role purpose, team context, and core impact..."
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>

              <div>
                <label
                  htmlFor="job-responsibilities"
                  className="block text-xs font-semibold text-slate-700"
                >
                  Key Responsibilities
                </label>
                <textarea
                  id="job-responsibilities"
                  rows={3}
                  value={form.responsibilities}
                  onChange={(e) => setField('responsibilities', e.target.value)}
                  placeholder="List primary day-to-day responsibilities and deliverables..."
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
                />
              </div>

              <div className="grid gap-4 sm:grid-cols-2">
                <SkillChipsInput
                  id="job-req-skills"
                  label="Required Skills"
                  hint="Core technical or domain skills required for candidate matching."
                  skills={form.requiredSkills}
                  onChange={(next) => setField('requiredSkills', next)}
                  tone="indigo"
                />
                <SkillChipsInput
                  id="job-pref-skills"
                  label="Preferred Skills (Nice-to-have)"
                  hint="Optional skills that give applicants an edge."
                  skills={form.preferredSkills}
                  onChange={(next) => setField('preferredSkills', next)}
                  tone="slate"
                />
              </div>

              <div>
                <label
                  htmlFor="job-qualifications"
                  className="block text-xs font-semibold text-slate-700"
                >
                  Qualifications
                </label>
                <textarea
                  id="job-qualifications"
                  rows={2}
                  value={form.qualifications}
                  onChange={(e) => setField('qualifications', e.target.value)}
                  placeholder="e.g. B.S. in Computer Science or equivalent production engineering experience..."
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                />
              </div>

              <div className="grid gap-4 sm:grid-cols-3">
                <div>
                  <label htmlFor="job-explevel" className="block text-xs font-semibold text-slate-700">
                    Experience Level
                  </label>
                  <select
                    id="job-explevel"
                    value={form.experienceLevel}
                    onChange={(e) => setField('experienceLevel', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="">Select level...</option>
                    {EXPERIENCE_LEVELS.map((lvl) => (
                      <option key={lvl} value={lvl}>
                        {lvl}
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label htmlFor="job-minexp" className="block text-xs font-semibold text-slate-700">
                    Min Experience (yrs)
                  </label>
                  <input
                    id="job-minexp"
                    type="number"
                    min="0"
                    max="60"
                    value={form.minExperience}
                    onChange={(e) => setField('minExperience', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label htmlFor="job-maxexp" className="block text-xs font-semibold text-slate-700">
                    Max Experience (yrs)
                  </label>
                  <input
                    id="job-maxexp"
                    type="number"
                    min="0"
                    max="60"
                    value={form.maxExperience}
                    onChange={(e) => setField('maxExperience', e.target.value)}
                    placeholder="Optional"
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
              </div>

              <div>
                <label htmlFor="job-benefits" className="block text-xs font-semibold text-slate-700">
                  Benefits &amp; Perks
                </label>
                <textarea
                  id="job-benefits"
                  rows={2}
                  value={form.benefits}
                  onChange={(e) => setField('benefits', e.target.value)}
                  placeholder="e.g. Health insurance, flexible remote stipend, annual learning budget..."
                  className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                />
              </div>
            </div>
          ) : (
            <div className="space-y-5">
              {/* Dates */}
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label htmlFor="job-opening-date" className="block text-xs font-semibold text-slate-700">
                    Opening Date
                  </label>
                  <input
                    id="job-opening-date"
                    type="date"
                    value={form.openingDate}
                    onChange={(e) => setField('openingDate', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label htmlFor="job-deadline" className="block text-xs font-semibold text-slate-700">
                    Application Deadline (Closing Date)
                  </label>
                  <input
                    id="job-deadline"
                    type="date"
                    value={form.applicationDeadline}
                    onChange={(e) => setField('applicationDeadline', e.target.value)}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                  <p className="mt-1 text-[11px] text-slate-500">
                    Must be strictly after the opening date if both dates are set.
                  </p>
                </div>
              </div>

              {/* Required Documents */}
              <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                <p className="text-xs font-semibold text-slate-700">Required Application Documents</p>
                <div className="mt-2.5 flex flex-wrap gap-2">
                  {allDocOptions.map((doc) => {
                    const checked = form.requiredDocuments.includes(doc);
                    return (
                      <button
                        key={doc}
                        type="button"
                        onClick={() => toggleDocument(doc)}
                        aria-pressed={checked}
                        className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold transition ${
                          checked
                            ? 'border-indigo-300 bg-indigo-600 text-white'
                            : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50'
                        }`}
                      >
                        {checked && <CheckCircle2 className="h-3.5 w-3.5" />}
                        {doc}
                      </button>
                    );
                  })}
                </div>
                <div className="mt-3 flex gap-2">
                  <input
                    type="text"
                    maxLength={120}
                    value={customDocDraft}
                    onChange={(e) => setCustomDocDraft(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        addCustomDocument();
                      }
                    }}
                    placeholder="Add custom required document..."
                    className="w-full rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs"
                  />
                  <button
                    type="button"
                    onClick={addCustomDocument}
                    className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                  >
                    Add
                  </button>
                </div>
              </div>

              {/* Screening Questions */}
              <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
                <p className="text-xs font-semibold text-slate-700">Screening Questions</p>
                <p className="mt-0.5 text-[11px] text-slate-500">
                  Add knockout or pre-screening questions applicants should answer when applying.
                </p>
                <div className="mt-2.5 flex gap-2">
                  <input
                    type="text"
                    maxLength={500}
                    value={questionDraft}
                    onChange={(e) => setQuestionDraft(e.target.value)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') {
                        e.preventDefault();
                        addQuestion();
                      }
                    }}
                    placeholder="e.g. Do you have legal work authorization in India?"
                    className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  />
                  <button
                    type="button"
                    onClick={addQuestion}
                    className="inline-flex shrink-0 items-center gap-1 rounded-xl bg-slate-900 px-3.5 py-2 text-xs font-semibold text-white hover:bg-slate-800"
                  >
                    <Plus className="h-3.5 w-3.5" />
                    Add
                  </button>
                </div>
                {form.screeningQuestions.length > 0 && (
                  <ul className="mt-3 space-y-2">
                    {form.screeningQuestions.map((q, index) => (
                      <li
                        key={`${index}-${q}`}
                        className="flex items-center justify-between gap-2 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs text-slate-800"
                      >
                        <span>
                          <strong className="text-slate-500">Q{index + 1}.</strong> {q}
                        </span>
                        <button
                          type="button"
                          onClick={() =>
                            setField(
                              'screeningQuestions',
                              form.screeningQuestions.filter((_, i) => i !== index)
                            )
                          }
                          aria-label={`Remove question ${index + 1}`}
                          className="rounded p-1 text-slate-400 hover:bg-rose-50 hover:text-rose-600"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </div>

              {/* Hiring Team Access */}
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="rounded-xl border border-slate-200 bg-white p-4">
                  <p className="text-xs font-semibold text-slate-700">Collaborating Recruiters</p>
                  <p className="mt-0.5 text-[11px] text-slate-500">
                    Grant visibility across same-company HR teammates.
                  </p>
                  <div className="mt-2.5 max-h-36 space-y-1.5 overflow-y-auto">
                    {teamOptions.recruiters.length === 0 ? (
                      <p className="text-xs text-slate-400">No teammates listed.</p>
                    ) : (
                      teamOptions.recruiters.map((r) => (
                        <label key={r.recruiterId} className="flex items-center gap-2 text-xs text-slate-700">
                          <input
                            type="checkbox"
                            checked={form.assignedRecruiterIds.includes(r.recruiterId)}
                            onChange={() => toggleTeamMember('assignedRecruiterIds', r.recruiterId)}
                            className="rounded border-slate-300 text-indigo-600"
                          />
                          <span className="truncate">
                            {r.fullName} {r.jobTitle ? `(${r.jobTitle})` : ''}
                          </span>
                        </label>
                      ))
                    )}
                  </div>
                </div>

                <div className="rounded-xl border border-slate-200 bg-white p-4">
                  <p className="text-xs font-semibold text-slate-700">Panel Interviewers Access</p>
                  <p className="mt-0.5 text-[11px] text-slate-500">
                    Pre-select interview panel members for this opening.
                  </p>
                  <div className="mt-2.5 max-h-36 space-y-1.5 overflow-y-auto">
                    {teamOptions.interviewers.length === 0 ? (
                      <p className="text-xs text-slate-400">No active interviewers listed.</p>
                    ) : (
                      teamOptions.interviewers.map((u) => (
                        <label key={u.id} className="flex items-center gap-2 text-xs text-slate-700">
                          <input
                            type="checkbox"
                            checked={form.assignedInterviewerIds.includes(u.id)}
                            onChange={() => toggleTeamMember('assignedInterviewerIds', u.id)}
                            className="rounded border-slate-300 text-indigo-600"
                          />
                          <span className="truncate">
                            {u.fullName} ({u.role})
                          </span>
                        </label>
                      ))
                    )}
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200 bg-slate-50 px-6 py-4">
          <div className="flex items-center gap-2">
            {previewMode ? (
              <button
                type="button"
                onClick={() => setPreviewMode(false)}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
              >
                <ArrowLeft className="h-3.5 w-3.5" />
                Back to Form
              </button>
            ) : (
              <>
                {step > 1 && (
                  <button
                    type="button"
                    onClick={() => setStep((s) => s - 1)}
                    className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Previous
                  </button>
                )}
                {step < 3 && (
                  <button
                    type="button"
                    onClick={() => setStep((s) => s + 1)}
                    className="inline-flex items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
                  >
                    Next
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                )}
                <button
                  type="button"
                  onClick={handleOpenPreview}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-indigo-200 bg-indigo-50 px-3 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-100"
                >
                  <Eye className="h-3.5 w-3.5" />
                  Preview Listing
                </button>
              </>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={saving}
              onClick={() => handleAction('draft')}
              className="rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-2 text-xs font-semibold text-amber-800 hover:bg-amber-100 disabled:opacity-60"
            >
              {editingJob ? 'Save Changes' : 'Save as Draft'}
            </button>
            {(!editingJob || editingJob.status === 'DRAFT' || editingJob.status === 'PAUSED') && (
              <button
                type="button"
                disabled={saving}
                onClick={() => handleAction('approval')}
                className="rounded-xl border border-indigo-200 bg-white px-3.5 py-2 text-xs font-semibold text-indigo-700 hover:bg-indigo-50 disabled:opacity-60"
              >
                Submit for Approval
              </button>
            )}
            {(!editingJob || editingJob.status !== 'OPEN') && (
              <button
                type="button"
                disabled={saving}
                onClick={() => handleAction('publish')}
                className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-2 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
              >
                {saving ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Send className="h-3.5 w-3.5" />}
                {editingJob ? 'Save & Publish' : 'Publish Opening'}
              </button>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
