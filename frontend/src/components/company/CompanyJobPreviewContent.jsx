import {
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  Clock,
  DollarSign,
  GraduationCap,
  Layers,
  MapPin,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { formatDate, formatEnumLabel, formatJobStatusLabel, formatSalaryRange, getJobStatusBadge } from '../../utils/formatters';

function buildDisplayLocation(job) {
  const parts = [job.city, job.state, job.country].filter((v) => v && v.trim());
  if (job.officeLocation && job.officeLocation.trim()) {
    return parts.length > 0 ? `${job.officeLocation} (${parts.join(', ')})` : job.officeLocation;
  }
  if (parts.length > 0) return parts.join(', ');
  return job.location || 'Location flexible';
}

export default function CompanyJobPreviewContent({
  job,
  showStatusBadge = true,
  showInternalDetails = false,
  recruiters = [],
  interviewers = [],
}) {
  if (!job) return null;

  const salaryLabel = formatSalaryRange(
    job.minSalary,
    job.maxSalary,
    job.currency || 'USD',
    job.salaryPeriod || 'ANNUAL'
  );
  const displayLocation = buildDisplayLocation(job);

  const recruiterMap = new Map(recruiters.map((r) => [r.id, r]));
  const interviewerMap = new Map(interviewers.map((u) => [u.id, u]));

  const expLabel =
    job.maxExperience != null && job.maxExperience > (job.minExperience ?? 0)
      ? `${job.minExperience ?? 0}–${job.maxExperience} years`
      : `${job.minExperience ?? 0}+ years`;

  return (
    <div className="space-y-6">
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              {job.jobCategory && (
                <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700">
                  {job.jobCategory}
                </span>
              )}
              {showStatusBadge && (
                <span
                  className={`rounded-full border px-3 py-1 text-xs font-semibold ${getJobStatusBadge(
                    job.status
                  )}`}
                >
                  {formatJobStatusLabel(job.status)}
                </span>
              )}
              <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                {formatEnumLabel(job.workMode)}
              </span>
            </div>
            <h2 className="mt-3 text-2xl font-bold tracking-tight text-slate-900">{job.title}</h2>
            <div className="mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600">
              <span className="inline-flex items-center gap-1.5 font-medium text-slate-800">
                <Building2 className="h-4 w-4 text-[#245B50]" />
                {job.company?.name || 'Company'}
              </span>
              {job.department && <span>• {job.department}</span>}
              {job.vacancies != null && (
                <span className="inline-flex items-center gap-1 rounded-md bg-emerald-50 px-2 py-0.5 text-xs font-semibold text-emerald-700">
                  <Users className="h-3.5 w-3.5" />
                  {job.vacancies} {job.vacancies === 1 ? 'Vacancy' : 'Vacancies'}
                </span>
              )}
            </div>
          </div>

          {job.publishedAt && (
            <div className="rounded-xl border border-slate-100 bg-slate-50 px-3.5 py-2 text-right text-xs text-slate-500">
              <p className="font-semibold text-slate-700">Published</p>
              <p>{formatDate(job.publishedAt)}</p>
            </div>
          )}
        </div>

        <div className="mt-5 flex flex-wrap gap-2.5 border-y border-slate-100 py-4 text-xs font-medium text-slate-700">
          <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
            <MapPin className="h-3.5 w-3.5 text-slate-500" />
            {displayLocation}
          </span>
          <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
            <Briefcase className="h-3.5 w-3.5 text-slate-500" />
            {formatEnumLabel(job.employmentType)}
          </span>
          <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
            <Clock className="h-3.5 w-3.5 text-slate-500" />
            {expLabel}
            {job.experienceLevel ? ` (${job.experienceLevel})` : ''}
          </span>
          {job.educationalQualification && (
            <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
              <GraduationCap className="h-3.5 w-3.5 text-slate-500" />
              {job.educationalQualification}
            </span>
          )}
          {salaryLabel && (
            <span className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-50 px-3 py-1.5 text-emerald-800">
              <DollarSign className="h-3.5 w-3.5" />
              {salaryLabel}
              {job.salaryNegotiable ? ' · Negotiable' : ''}
            </span>
          )}
          {!salaryLabel && job.salaryNegotiable && (
            <span className="inline-flex items-center gap-1.5 rounded-lg bg-emerald-50 px-3 py-1.5 text-emerald-800">
              <DollarSign className="h-3.5 w-3.5" />
              Salary Negotiable
            </span>
          )}
          {job.openingDate && (
            <span className="inline-flex items-center gap-1.5 rounded-lg bg-slate-100 px-3 py-1.5">
              <Calendar className="h-3.5 w-3.5 text-slate-500" />
              Opens {formatDate(job.openingDate)}
            </span>
          )}
          {job.applicationDeadline && (
            <span className="inline-flex items-center gap-1.5 rounded-lg bg-amber-50 px-3 py-1.5 text-amber-800">
              <Calendar className="h-3.5 w-3.5" />
              Apply before {formatDate(job.applicationDeadline)}
            </span>
          )}
        </div>

        <div className="mt-6 space-y-6">
          <div>
            <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Job Description
            </h3>
            <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
              {job.description}
            </p>
          </div>

          {job.responsibilities && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Key Responsibilities
              </h3>
              <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                {job.responsibilities}
              </p>
            </div>
          )}

          {job.requiredSkills?.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Required Skills
              </h3>
              <div className="mt-2.5 flex flex-wrap gap-2">
                {job.requiredSkills.map((skill) => (
                  <span
                    key={skill}
                    className="rounded-xl border border-indigo-100 bg-indigo-50/80 px-3 py-1 text-xs font-semibold text-indigo-700"
                  >
                    {skill}
                  </span>
                ))}
              </div>
            </div>
          )}

          {job.preferredSkills?.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Preferred Skills
              </h3>
              <div className="mt-2.5 flex flex-wrap gap-2">
                {job.preferredSkills.map((skill) => (
                  <span
                    key={skill}
                    className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-1 text-xs font-medium text-slate-700"
                  >
                    {skill}
                  </span>
                ))}
              </div>
            </div>
          )}

          {(job.qualifications || job.educationalQualification) && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Qualifications
              </h3>
              <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                {job.qualifications || job.educationalQualification}
              </p>
            </div>
          )}

          {job.benefits && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Benefits &amp; Perks
              </h3>
              <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-slate-700">
                {job.benefits}
              </p>
            </div>
          )}

          {job.requiredDocuments?.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Required Application Documents
              </h3>
              <div className="mt-2 flex flex-wrap gap-2">
                {job.requiredDocuments.map((doc) => (
                  <span
                    key={doc}
                    className="rounded-xl border border-emerald-100 bg-emerald-50 px-3 py-1 text-xs font-semibold text-emerald-700"
                  >
                    {doc}
                  </span>
                ))}
              </div>
            </div>
          )}

          {job.screeningQuestions?.length > 0 && (
            <div>
              <h3 className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                Application Screening Questions
              </h3>
              <ul className="mt-2 list-disc space-y-1 pl-5 text-sm text-slate-700">
                {job.screeningQuestions.map((question, idx) => (
                  <li key={`${idx}-${question}`}>{question}</li>
                ))}
              </ul>
            </div>
          )}
        </div>
      </div>

      {showInternalDetails && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center gap-2 text-slate-900">
            <ShieldCheck className="h-5 w-5 text-[#245B50]" />
            <h3 className="text-base font-semibold">Recruitment Configuration & Internal Details</h3>
          </div>

          <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
              <p className="text-xs font-medium text-slate-500">Hiring Manager</p>
              <p className="mt-1 text-sm font-semibold text-slate-900">
                {job.hiringManager || 'Not specified'}
              </p>
            </div>
            <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
              <p className="text-xs font-medium text-slate-500">Assigned Recruiters</p>
              <div className="mt-1 flex flex-wrap gap-1.5">
                {job.assignedRecruiterIds?.length > 0 ? (
                  job.assignedRecruiterIds.map((rid) => {
                    const r = recruiterMap.get(rid);
                    return (
                      <span
                        key={rid}
                        className="rounded-md bg-white px-2 py-0.5 text-xs font-medium text-slate-800 shadow-xs ring-1 ring-slate-200"
                      >
                        {r ? r.fullName : `Recruiter #${rid}`}
                      </span>
                    );
                  })
                ) : (
                  <span className="text-sm text-slate-500">{job.recruiterName || 'Company Admin'}</span>
                )}
              </div>
            </div>
            <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
              <p className="text-xs font-medium text-slate-500">Assigned Interviewers</p>
              <div className="mt-1 flex flex-wrap gap-1.5">
                {job.assignedInterviewerIds?.length > 0 ? (
                  job.assignedInterviewerIds.map((uid) => {
                    const u = interviewerMap.get(uid);
                    return (
                      <span
                        key={uid}
                        className="rounded-md bg-white px-2 py-0.5 text-xs font-medium text-slate-800 shadow-xs ring-1 ring-slate-200"
                      >
                        {u ? u.fullName : `Interviewer #${uid}`}
                      </span>
                    );
                  })
                ) : (
                  <span className="text-sm text-slate-500">None pre-assigned</span>
                )}
              </div>
            </div>
          </div>

          {(job.interviewRounds || job.screeningCriteria) && (
            <div className="mt-4 grid gap-4 md:grid-cols-2">
              {job.interviewRounds && (
                <div className="rounded-xl border border-slate-100 bg-slate-50 p-4">
                  <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <Layers className="h-3.5 w-3.5" />
                    Interview Rounds
                  </div>
                  <p className="mt-2 whitespace-pre-line text-sm text-slate-700">
                    {job.interviewRounds}
                  </p>
                </div>
              )}
              {job.screeningCriteria && (
                <div className="rounded-xl border border-slate-100 bg-slate-50 p-4">
                  <div className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wide text-slate-500">
                    <CheckCircle2 className="h-3.5 w-3.5" />
                    Application Screening Criteria
                  </div>
                  <p className="mt-2 whitespace-pre-line text-sm text-slate-700">
                    {job.screeningCriteria}
                  </p>
                </div>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
