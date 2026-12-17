import { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  Briefcase,
  Building2,
  CheckCircle2,
  DollarSign,
  Eye,
  FileText,
  Loader2,
  MapPin,
  Plus,
  Save,
  Send,
  Users,
  X,
} from 'lucide-react';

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

export function buildEmptyJobForm(initialJob = null) {
  return {
    title: initialJob?.title || '',
    department: initialJob?.department || '',
    jobCategory: initialJob?.jobCategory || '',
    employmentType: initialJob?.employmentType || 'FULL_TIME',
    workMode: initialJob?.workMode || 'ONSITE',
    description: initialJob?.description || '',
    responsibilities: initialJob?.responsibilities || '',
    requiredSkills: initialJob?.requiredSkills || [],
    preferredSkills: initialJob?.preferredSkills || [],
    educationalQualification: initialJob?.educationalQualification || '',
    experienceLevel: initialJob?.experienceLevel || '',
    minExperience: initialJob?.minExperience ?? 0,
    maxExperience: initialJob?.maxExperience ?? '',
    minSalary: initialJob?.minSalary ?? '',
    maxSalary: initialJob?.maxSalary ?? '',
    salaryPeriod: initialJob?.salaryPeriod || 'ANNUAL',
    currency: initialJob?.currency || 'USD',
    salaryNegotiable: Boolean(initialJob?.salaryNegotiable),
    location: initialJob?.location || '',
    country: initialJob?.country || '',
    state: initialJob?.state || '',
    city: initialJob?.city || '',
    officeLocation: initialJob?.officeLocation || '',
    vacancies: initialJob?.vacancies ?? 1,
    applicationDeadline: initialJob?.applicationDeadline || '',
    hiringManager: initialJob?.hiringManager || '',
    assignedRecruiterIds: initialJob?.assignedRecruiterIds || [],
    assignedInterviewerIds: initialJob?.assignedInterviewerIds || [],
    interviewRounds: initialJob?.interviewRounds || '',
    screeningCriteria: initialJob?.screeningCriteria || '',
  };
}

function SkillTagInput({ label, hint, skills, onChange, badgeTone = 'indigo' }) {
  const [draft, setDraft] = useState('');

  const addDraftSkills = () => {
    const tokens = draft
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
    if (tokens.length === 0) return;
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

  const removeSkill = (target) => {
    onChange(skills.filter((s) => s !== target));
  };

  const pillClasses =
    badgeTone === 'indigo'
      ? 'border-indigo-200 bg-indigo-50 text-indigo-700'
      : 'border-slate-200 bg-slate-100 text-slate-700';

  return (
    <div>
      <label className="block text-xs font-medium text-slate-700">{label}</label>
      {hint && <p className="mt-0.5 text-xs text-slate-500">{hint}</p>}
      <div className="mt-1.5 flex gap-2">
        <input
          type="text"
          value={draft}
          onChange={(e) => setDraft(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ',') {
              e.preventDefault();
              addDraftSkills();
            }
          }}
          placeholder="Type skill and press Enter or comma (e.g. Java, React, SQL)"
          className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
        />
        <button
          type="button"
          onClick={addDraftSkills}
          className="inline-flex shrink-0 items-center gap-1 rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50"
        >
          <Plus className="h-3.5 w-3.5" />
          Add
        </button>
      </div>
      {skills.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1.5">
          {skills.map((skill) => (
            <span
              key={skill}
              className={`inline-flex items-center gap-1 rounded-lg border px-2.5 py-1 text-xs font-semibold ${pillClasses}`}
            >
              {skill}
              <button
                type="button"
                onClick={() => removeSkill(skill)}
                className="rounded-full p-0.5 hover:bg-black/10"
                aria-label={`Remove ${skill}`}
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

export default function CompanyJobForm({
  mode = 'create',
  companyName = '',
  initialJob = null,
  recruiters = [],
  interviewers = [],
  submitting = false,
  serverError = '',
  onSubmit,
  onCancel,
}) {
  const [form, setForm] = useState(() => buildEmptyJobForm(initialJob));
  const [initialSnapshot, setInitialSnapshot] = useState(() =>
    JSON.stringify(buildEmptyJobForm(initialJob))
  );
  const [validationError, setValidationError] = useState('');
  const [confirmPublishOpen, setConfirmPublishOpen] = useState(false);
  const [confirmDiscardOpen, setConfirmDiscardOpen] = useState(false);

  useEffect(() => {
    const next = buildEmptyJobForm(initialJob);
    setForm(next);
    setInitialSnapshot(JSON.stringify(next));
  }, [initialJob]);

  const isDirty = useMemo(() => JSON.stringify(form) !== initialSnapshot, [form, initialSnapshot]);

  useEffect(() => {
    const handleBeforeUnload = (e) => {
      if (isDirty && !submitting) {
        e.preventDefault();
        e.returnValue = '';
      }
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [isDirty, submitting]);

  const setField = (key, value) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const toggleId = (fieldKey, targetId) => {
    setForm((prev) => {
      const exists = prev[fieldKey].includes(targetId);
      return {
        ...prev,
        [fieldKey]: exists
          ? prev[fieldKey].filter((id) => id !== targetId)
          : [...prev[fieldKey], targetId],
      };
    });
  };

  const buildPayloadAndValidate = (publishImmediately = false) => {
    setValidationError('');
    const title = form.title.trim();
    const description = form.description.trim();

    if (title.length < 3 || title.length > 160) {
      setValidationError('Job title must be between 3 and 160 characters.');
      return null;
    }
    if (description.length < 10) {
      setValidationError('Job description must be at least 10 characters.');
      return null;
    }

    const minExp = form.minExperience === '' ? 0 : Number(form.minExperience);
    const maxExp = form.maxExperience === '' ? null : Number(form.maxExperience);
    if (Number.isNaN(minExp) || minExp < 0 || minExp > 60) {
      setValidationError('Minimum experience must be between 0 and 60 years.');
      return null;
    }
    if (maxExp !== null && (Number.isNaN(maxExp) || maxExp < minExp || maxExp > 60)) {
      setValidationError('Maximum experience must be greater than or equal to minimum experience.');
      return null;
    }

    const minSalary = form.minSalary === '' ? null : Number(form.minSalary);
    const maxSalary = form.maxSalary === '' ? null : Number(form.maxSalary);
    if (minSalary !== null && (Number.isNaN(minSalary) || minSalary < 0)) {
      setValidationError('Minimum salary cannot be negative.');
      return null;
    }
    if (maxSalary !== null && (Number.isNaN(maxSalary) || maxSalary < 0)) {
      setValidationError('Maximum salary cannot be negative.');
      return null;
    }
    if (minSalary !== null && maxSalary !== null && minSalary > maxSalary) {
      setValidationError('Minimum salary cannot exceed maximum salary.');
      return null;
    }

    const hasAnyLocation =
      Boolean(form.location.trim()) ||
      Boolean(form.city.trim()) ||
      Boolean(form.state.trim()) ||
      Boolean(form.country.trim()) ||
      Boolean(form.officeLocation.trim()) ||
      form.workMode === 'REMOTE';
    if (!hasAnyLocation) {
      setValidationError(
        'Please specify a city, state, country, office location, or select Remote work mode.'
      );
      return null;
    }

    const vacancies = Number(form.vacancies || 1);
    if (Number.isNaN(vacancies) || vacancies < 1 || vacancies > 1000) {
      setValidationError('Number of vacancies must be between 1 and 1000.');
      return null;
    }

    if (
      (publishImmediately || initialJob?.status === 'OPEN') &&
      form.applicationDeadline &&
      form.applicationDeadline < new Date().toISOString().slice(0, 10)
    ) {
      setValidationError('Application deadline cannot be in the past for a published job.');
      return null;
    }

    const payload = {
      title,
      department: form.department.trim() || null,
      jobCategory: form.jobCategory.trim() || null,
      employmentType: form.employmentType,
      workMode: form.workMode,
      description,
      responsibilities: form.responsibilities.trim() || null,
      requiredSkills: form.requiredSkills,
      preferredSkills: form.preferredSkills,
      educationalQualification: form.educationalQualification.trim() || null,
      experienceLevel: form.experienceLevel.trim() || null,
      minExperience: minExp,
      maxExperience: maxExp,
      minSalary,
      maxSalary,
      salaryPeriod: form.salaryPeriod,
      currency: form.currency || 'USD',
      salaryNegotiable: Boolean(form.salaryNegotiable),
      location: form.location.trim() || null,
      country: form.country.trim() || null,
      state: form.state.trim() || null,
      city: form.city.trim() || null,
      officeLocation: form.officeLocation.trim() || null,
      vacancies,
      applicationDeadline: form.applicationDeadline || null,
      hiringManager: form.hiringManager.trim() || null,
      assignedRecruiterIds: form.assignedRecruiterIds,
      assignedInterviewerIds: form.assignedInterviewerIds,
      interviewRounds: form.interviewRounds.trim() || null,
      screeningCriteria: form.screeningCriteria.trim() || null,
    };

    if (mode === 'create') {
      payload.publishImmediately = publishImmediately;
    }

    return payload;
  };

  const handleAction = async (intent) => {
    const publishImmediately = intent === 'publish';
    const payload = buildPayloadAndValidate(publishImmediately);
    if (!payload) return;
    setConfirmPublishOpen(false);
    await onSubmit(payload, intent);
  };

  const handleCancelClick = () => {
    if (isDirty) {
      setConfirmDiscardOpen(true);
    } else {
      onCancel();
    }
  };

  const combinedError = validationError || serverError;

  return (
    <div className="space-y-6">
      {combinedError && (
        <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{combinedError}</span>
        </div>
      )}

      {/* 1. Basic Information */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-2 text-slate-900">
            <Briefcase className="h-5 w-5 text-[#245B50]" />
            <h2 className="text-base font-semibold">1. Basic Information</h2>
          </div>
          {companyName && (
            <span className="inline-flex items-center gap-1.5 rounded-full border border-emerald-200 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-800">
              <Building2 className="h-3.5 w-3.5" />
              Company: {companyName}
            </span>
          )}
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-700">Job Title *</label>
            <input
              type="text"
              required
              value={form.title}
              onChange={(e) => setField('title', e.target.value)}
              placeholder="e.g., Senior Backend Java Engineer"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Company Name</label>
            <input
              type="text"
              disabled
              value={companyName || 'Assigned automatically'}
              className="mt-1 w-full cursor-not-allowed rounded-xl border border-slate-200 bg-slate-100 px-3.5 py-2 text-sm font-medium text-slate-600"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Department</label>
            <input
              type="text"
              value={form.department}
              onChange={(e) => setField('department', e.target.value)}
              placeholder="e.g., Engineering, Product, Sales"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Job Category</label>
            <input
              type="text"
              value={form.jobCategory}
              onChange={(e) => setField('jobCategory', e.target.value)}
              placeholder="e.g., Software Development"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-slate-700">Employment Type *</label>
              <select
                value={form.employmentType}
                onChange={(e) => setField('employmentType', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              >
                <option value="FULL_TIME">Full-Time</option>
                <option value="PART_TIME">Part-Time</option>
                <option value="INTERNSHIP">Internship</option>
                <option value="CONTRACT">Contract</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-slate-700">Work Mode *</label>
              <select
                value={form.workMode}
                onChange={(e) => setField('workMode', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              >
                <option value="ONSITE">Onsite</option>
                <option value="HYBRID">Hybrid</option>
                <option value="REMOTE">Remote</option>
              </select>
            </div>
          </div>
        </div>
      </section>

      {/* 2. Job Description & Requirements */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 pb-4 text-slate-900">
          <FileText className="h-5 w-5 text-[#245B50]" />
          <h2 className="text-base font-semibold">2. Job Description & Qualifications</h2>
        </div>

        <div className="mt-5 space-y-4">
          <div>
            <label className="block text-xs font-medium text-slate-700">Job Description *</label>
            <textarea
              required
              rows={5}
              value={form.description}
              onChange={(e) => setField('description', e.target.value)}
              placeholder="Summarize the role, mission, team impact, and technical environment..."
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Job Responsibilities</label>
            <textarea
              rows={4}
              value={form.responsibilities}
              onChange={(e) => setField('responsibilities', e.target.value)}
              placeholder="List key day-to-day deliverables, ownership areas, and team collaboration..."
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div className="grid gap-4 md:grid-cols-2">
            <SkillTagInput
              label="Required Skills"
              hint="Used in ATS candidate match scoring."
              skills={form.requiredSkills}
              onChange={(next) => setField('requiredSkills', next)}
              badgeTone="indigo"
            />
            <SkillTagInput
              label="Preferred Skills (Nice-to-Have)"
              hint="Displayed to candidates without penalizing match score."
              skills={form.preferredSkills}
              onChange={(next) => setField('preferredSkills', next)}
              badgeTone="slate"
            />
          </div>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div>
              <label className="block text-xs font-medium text-slate-700">
                Educational Qualification
              </label>
              <input
                type="text"
                value={form.educationalQualification}
                onChange={(e) => setField('educationalQualification', e.target.value)}
                placeholder="e.g., B.Tech / B.E. in CS or equivalent"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-700">Experience Level</label>
              <input
                type="text"
                list="experience-level-options"
                value={form.experienceLevel}
                onChange={(e) => setField('experienceLevel', e.target.value)}
                placeholder="e.g., Senior (5+ yrs)"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              />
              <datalist id="experience-level-options">
                {EXPERIENCE_LEVELS.map((lvl) => (
                  <option key={lvl} value={lvl} />
                ))}
              </datalist>
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-700">
                Min Experience (Years)
              </label>
              <input
                type="number"
                min={0}
                max={60}
                value={form.minExperience}
                onChange={(e) => setField('minExperience', e.target.value)}
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-slate-700">
                Max Experience (Years)
              </label>
              <input
                type="number"
                min={0}
                max={60}
                value={form.maxExperience}
                onChange={(e) => setField('maxExperience', e.target.value)}
                placeholder="Optional"
                className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
              />
            </div>
          </div>
        </div>
      </section>

      {/* 3. Salary Details */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 pb-4 text-slate-900">
          <DollarSign className="h-5 w-5 text-[#245B50]" />
          <h2 className="text-base font-semibold">3. Salary Details</h2>
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
          <div>
            <label className="block text-xs font-medium text-slate-700">Minimum Salary</label>
            <input
              type="number"
              min={0}
              step="0.01"
              value={form.minSalary}
              onChange={(e) => setField('minSalary', e.target.value)}
              placeholder="e.g., 90000"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Maximum Salary</label>
            <input
              type="number"
              min={0}
              step="0.01"
              value={form.maxSalary}
              onChange={(e) => setField('maxSalary', e.target.value)}
              placeholder="e.g., 130000"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Salary Period</label>
            <select
              value={form.salaryPeriod}
              onChange={(e) => setField('salaryPeriod', e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            >
              <option value="ANNUAL">Annual</option>
              <option value="MONTHLY">Monthly</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Currency</label>
            <select
              value={form.currency}
              onChange={(e) => setField('currency', e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            >
              {CURRENCIES.map((cur) => (
                <option key={cur} value={cur}>
                  {cur}
                </option>
              ))}
            </select>
          </div>

          <div className="flex items-end pb-2">
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-slate-700">
              <input
                type="checkbox"
                checked={form.salaryNegotiable}
                onChange={(e) => setField('salaryNegotiable', e.target.checked)}
                className="h-4 w-4 rounded border-slate-300 text-[#245B50] focus:ring-[#245B50]"
              />
              Allow Salary Negotiation
            </label>
          </div>
        </div>
      </section>

      {/* 4. Job Location */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 pb-4 text-slate-900">
          <MapPin className="h-5 w-5 text-[#245B50]" />
          <h2 className="text-base font-semibold">4. Job Location</h2>
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <label className="block text-xs font-medium text-slate-700">Country</label>
            <input
              type="text"
              value={form.country}
              onChange={(e) => setField('country', e.target.value)}
              placeholder="e.g., India, United States"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">State / Province</label>
            <input
              type="text"
              value={form.state}
              onChange={(e) => setField('state', e.target.value)}
              placeholder="e.g., Karnataka, California"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">City</label>
            <input
              type="text"
              value={form.city}
              onChange={(e) => setField('city', e.target.value)}
              placeholder="e.g., Bengaluru, San Francisco"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Office Location</label>
            <input
              type="text"
              value={form.officeLocation}
              onChange={(e) => setField('officeLocation', e.target.value)}
              placeholder="e.g., Tech Park Building B, Floor 4"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div className="sm:col-span-2 lg:col-span-4">
            <label className="block text-xs font-medium text-slate-700">
              Display Location Summary (Optional — auto-built from City/State/Country if left blank)
            </label>
            <input
              type="text"
              value={form.location}
              onChange={(e) => setField('location', e.target.value)}
              placeholder="e.g., Bengaluru, Karnataka, India (or leave blank to auto-compose)"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>
        </div>
      </section>

      {/* 5. Recruitment Details */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2 border-b border-slate-100 pb-4 text-slate-900">
          <Users className="h-5 w-5 text-[#245B50]" />
          <h2 className="text-base font-semibold">5. Recruitment Details & Team</h2>
        </div>

        <div className="mt-5 grid gap-4 sm:grid-cols-3">
          <div>
            <label className="block text-xs font-medium text-slate-700">
              Number of Vacancies *
            </label>
            <input
              type="number"
              min={1}
              max={1000}
              required
              value={form.vacancies}
              onChange={(e) => setField('vacancies', e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">
              Application Deadline
            </label>
            <input
              type="date"
              value={form.applicationDeadline}
              onChange={(e) => setField('applicationDeadline', e.target.value)}
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-slate-700">Hiring Manager</label>
            <input
              type="text"
              value={form.hiringManager}
              onChange={(e) => setField('hiringManager', e.target.value)}
              placeholder="e.g., Priya Sharma (VP Engineering)"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>
        </div>

        <div className="mt-5 grid gap-4 md:grid-cols-2">
          <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
            <p className="text-xs font-semibold text-slate-700">Assigned Recruiters</p>
            <p className="mt-0.5 text-xs text-slate-500">
              Select company recruiters authorized to manage this job.
            </p>
            {recruiters.length === 0 ? (
              <p className="mt-2 text-xs text-slate-500">
                No recruiters added yet. You can still post and manage this job directly as Company
                Admin.
              </p>
            ) : (
              <div className="mt-3 flex max-h-40 flex-wrap gap-2 overflow-y-auto">
                {recruiters.map((r) => {
                  const selected = form.assignedRecruiterIds.includes(r.id);
                  return (
                    <button
                      key={r.id}
                      type="button"
                      onClick={() => toggleId('assignedRecruiterIds', r.id)}
                      className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
                        selected
                          ? 'border-[#245B50] bg-[#245B50] text-white'
                          : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
                      }`}
                    >
                      {selected && <CheckCircle2 className="h-3.5 w-3.5" />}
                      {r.fullName}
                    </button>
                  );
                })}
              </div>
            )}
          </div>

          <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
            <p className="text-xs font-semibold text-slate-700">Assigned Interviewers</p>
            <p className="mt-0.5 text-xs text-slate-500">
              Select interviewers / panel members for upcoming evaluation rounds.
            </p>
            {interviewers.length === 0 ? (
              <p className="mt-2 text-xs text-slate-500">
                No active interviewers currently listed.
              </p>
            ) : (
              <div className="mt-3 flex max-h-40 flex-wrap gap-2 overflow-y-auto">
                {interviewers.map((u) => {
                  const selected = form.assignedInterviewerIds.includes(u.id);
                  return (
                    <button
                      key={u.id}
                      type="button"
                      onClick={() => toggleId('assignedInterviewerIds', u.id)}
                      className={`inline-flex items-center gap-1.5 rounded-lg border px-2.5 py-1.5 text-xs font-medium transition ${
                        selected
                          ? 'border-indigo-600 bg-indigo-600 text-white'
                          : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
                      }`}
                    >
                      {selected && <CheckCircle2 className="h-3.5 w-3.5" />}
                      {u.fullName}
                    </button>
                  );
                })}
              </div>
            )}
          </div>
        </div>

        <div className="mt-4 grid gap-4 md:grid-cols-2">
          <div>
            <label className="block text-xs font-medium text-slate-700">Interview Rounds</label>
            <textarea
              rows={3}
              value={form.interviewRounds}
              onChange={(e) => setField('interviewRounds', e.target.value)}
              placeholder="e.g., 1. Technical Screening&#10;2. Architecture & System Design&#10;3. Managerial / Culture Fit"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-700">
              Application Screening Criteria
            </label>
            <textarea
              rows={3}
              value={form.screeningCriteria}
              onChange={(e) => setField('screeningCriteria', e.target.value)}
              placeholder="e.g., Minimum 60% skill match, strong Spring Boot experience, notice period <= 60 days"
              className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-[#245B50] focus:outline-none"
            />
          </div>
        </div>
      </section>

      {/* Bottom Action Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-slate-200 bg-white px-6 py-4 shadow-sm">
        <button
          type="button"
          disabled={submitting}
          onClick={handleCancelClick}
          className="rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          Cancel
        </button>

        <div className="flex flex-wrap items-center gap-3">
          {mode === 'create' ? (
            <>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleAction('draft')}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
              >
                {submitting ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <Save className="h-4 w-4" />
                )}
                Save as Draft
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleAction('preview')}
                className="inline-flex items-center gap-2 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2.5 text-sm font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-60"
              >
                <Eye className="h-4 w-4" />
                Save & Preview
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => {
                  if (buildPayloadAndValidate(true)) {
                    setConfirmPublishOpen(true);
                  }
                }}
                className="inline-flex items-center gap-2 rounded-xl bg-[#245B50] px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#1b463d] disabled:opacity-60"
              >
                <Send className="h-4 w-4" />
                Publish Job
              </button>
            </>
          ) : (
            <>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleAction('preview')}
                className="inline-flex items-center gap-2 rounded-xl border border-indigo-200 bg-indigo-50 px-4 py-2.5 text-sm font-semibold text-indigo-700 hover:bg-indigo-100 disabled:opacity-60"
              >
                <Eye className="h-4 w-4" />
                Save & Preview
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleAction('save')}
                className="inline-flex items-center gap-2 rounded-xl bg-[#245B50] px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-[#1b463d] disabled:opacity-60"
              >
                {submitting ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <Save className="h-4 w-4" />
                )}
                Save Changes
              </button>
            </>
          )}
        </div>
      </div>

      {/* Confirm Publish Modal */}
      {confirmPublishOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <h3 className="text-lg font-bold text-slate-900">Publish Job Opening?</h3>
            <p className="mt-2 text-sm text-slate-600">
              Publishing <strong>{form.title}</strong> makes it immediately visible on the Candidate
              Job Search portal and allows candidates to apply.
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmPublishOpen(false)}
                className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Review Form
              </button>
              <button
                type="button"
                disabled={submitting}
                onClick={() => handleAction('publish')}
                className="inline-flex items-center gap-2 rounded-xl bg-[#245B50] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1b463d]"
              >
                {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
                Confirm & Publish
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Confirm Discard Modal */}
      {confirmDiscardOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">
            <h3 className="text-lg font-bold text-slate-900">Discard Unsaved Changes?</h3>
            <p className="mt-2 text-sm text-slate-600">
              You have unsaved changes in this job opening form. Leaving now will discard your
              edits.
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmDiscardOpen(false)}
                className="rounded-xl border border-slate-300 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
              >
                Keep Editing
              </button>
              <button
                type="button"
                onClick={() => {
                  setConfirmDiscardOpen(false);
                  onCancel();
                }}
                className="rounded-xl bg-rose-600 px-4 py-2 text-sm font-semibold text-white hover:bg-rose-700"
              >
                Discard Changes
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
