import {
  AlertCircle,
  Bookmark,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  Loader2,
  MapPin,
  Trash2,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatCandidateStageLabel,
  formatDate,
  formatEnumLabel,
  formatSalaryRange,
  getStageBadge,
} from '../../utils/formatters';

function getAvailabilityBadge(status) {
  switch (status) {
    case 'CLOSED':
      return { label: 'Closed', classes: 'bg-slate-100 text-slate-700 border-slate-300' };
    case 'EXPIRED':
      return { label: 'Expired', classes: 'bg-amber-50 text-amber-800 border-amber-200' };
    case 'UNAVAILABLE':
      return { label: 'Unavailable', classes: 'bg-rose-50 text-rose-700 border-rose-200' };
    default:
      return null;
  }
}

export default function CandidateSavedJobsPage() {
  const [savedJobs, setSavedJobs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [removingId, setRemovingId] = useState(null);

  const loadSavedJobs = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listSavedJobs();
      setSavedJobs(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load saved jobs.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadSavedJobs();
  }, [loadSavedJobs]);

  const handleRemove = async (job) => {
    setRemovingId(job.id);
    setError('');
    setNotice('');
    try {
      await recruitmentApi.removeSavedJob(job.id);
      setSavedJobs((prev) => prev.filter((item) => item.job.id !== job.id));
      setNotice(`Removed "${job.title}" from your Saved Jobs.`);
    } catch (err) {
      setError(extractApiError(err, 'Unable to remove saved job.').message);
    } finally {
      setRemovingId(null);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">Saved Jobs</h1>
            <p className="mt-1 text-sm text-slate-600">
              Vacancies you bookmarked across sessions. Closed or expired listings are clearly marked
              so you can remove them anytime.
            </p>
          </div>
          <Link
            to="/jobs"
            className="inline-flex items-center gap-2 self-start rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700"
          >
            <Briefcase className="h-4 w-4" />
            Browse Open Jobs
          </Link>
        </div>

        {notice && (
          <div className="mt-5 flex items-center gap-2 rounded-2xl border border-emerald-200 bg-emerald-50 px-5 py-3 text-sm text-emerald-800">
            <CheckCircle2 className="h-4 w-4 shrink-0" />
            <span>{notice}</span>
          </div>
        )}

        <div className="mt-6">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading saved jobs...
            </div>
          ) : error ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error}</span>
            </div>
          ) : savedJobs.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Bookmark className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No saved jobs yet</h2>
              <p className="mt-1 text-sm text-slate-600">
                Save interesting published openings from the job board to review and apply later.
              </p>
              <Link
                to="/jobs"
                className="mt-5 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700"
              >
                Browse Jobs
              </Link>
            </div>
          ) : (
            <div className="grid gap-5 md:grid-cols-2">
              {savedJobs.map(
                ({
                  id,
                  savedAt,
                  available,
                  availabilityStatus,
                  availabilityMessage,
                  alreadyApplied,
                  applicationStatus,
                  job,
                }) => {
                const salary = formatSalaryRange(
                  job.minSalary,
                  job.maxSalary,
                  job.currency || '',
                  job.salaryPeriod || ''
                );
                const unavailableBadge = !available
                  ? getAvailabilityBadge(availabilityStatus)
                  : null;

                return (
                  <article
                    key={id}
                    className={`flex flex-col justify-between rounded-2xl border p-6 shadow-sm ${
                      available
                        ? 'border-slate-200 bg-white'
                        : 'border-slate-200 bg-slate-50/80 opacity-90'
                    }`}
                  >
                    <div>
                      <div className="flex items-start justify-between gap-3">
                        <div>
                          {available ? (
                            <Link
                              to={`/jobs/${job.id}`}
                              className="text-lg font-semibold text-slate-900 hover:text-indigo-600"
                            >
                              {job.title}
                            </Link>
                          ) : (
                            <h2 className="text-lg font-semibold text-slate-700">{job.title}</h2>
                          )}
                          <div className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-slate-600">
                            <span className="inline-flex items-center gap-1">
                              <Building2 className="h-4 w-4 text-slate-400" />
                              {job.company?.name}
                            </span>
                            {job.department && (
                              <span className="text-slate-400">• {job.department}</span>
                            )}
                          </div>
                        </div>

                        <div className="flex shrink-0 flex-col items-end gap-1.5">
                          <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                            {formatEnumLabel(job.workMode)}
                          </span>
                          {alreadyApplied && (
                            <span
                              className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getStageBadge(
                                applicationStatus
                              )}`}
                            >
                              Applied ({formatCandidateStageLabel(applicationStatus)})
                            </span>
                          )}
                          {unavailableBadge && (
                            <span
                              className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${unavailableBadge.classes}`}
                            >
                              {unavailableBadge.label}
                            </span>
                          )}
                        </div>
                      </div>

                      {!available && availabilityMessage && (
                        <div className="mt-3 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2 text-xs text-amber-800">
                          {availabilityMessage}
                        </div>
                      )}

                      <p className="mt-3 line-clamp-2 text-sm text-slate-600">{job.description}</p>

                      {job.requiredSkills?.length > 0 && (
                        <div className="mt-4 flex flex-wrap gap-1.5">
                          {job.requiredSkills.slice(0, 5).map((skill) => (
                            <span
                              key={skill}
                              className="rounded-lg bg-slate-100 px-2.5 py-1 text-xs font-medium text-slate-700"
                            >
                              {skill}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>

                    <div className="mt-5 border-t border-slate-100 pt-4">
                      <div className="flex flex-wrap items-center gap-3 text-xs text-slate-500">
                        <span className="inline-flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5" />
                          {job.location}
                        </span>
                        <span>{formatEnumLabel(job.employmentType)}</span>
                        {salary && <span className="font-medium text-slate-700">{salary}</span>}
                        {job.applicationDeadline && (
                          <span className="inline-flex items-center gap-1 text-amber-700">
                            <Calendar className="h-3.5 w-3.5" />
                            Closes {formatDate(job.applicationDeadline)}
                          </span>
                        )}
                      </div>

                      <div className="mt-4 flex items-center justify-between gap-3">
                        <span className="text-xs text-slate-400">
                          Saved {formatDate(savedAt)}
                        </span>
                        <div className="flex flex-wrap items-center gap-2">
                          <button
                            type="button"
                            disabled={removingId === job.id}
                            onClick={() => handleRemove(job)}
                            className="inline-flex items-center gap-1 rounded-xl border border-rose-200 bg-white px-3 py-1.5 text-xs font-semibold text-rose-600 hover:bg-rose-50 disabled:opacity-50"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                            Remove
                          </button>
                          {available && (
                            <Link
                              to={`/jobs/${job.id}`}
                              className="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                            >
                              View Details
                            </Link>
                          )}
                          {alreadyApplied ? (
                            <Link
                              to="/candidate/applications"
                              className="inline-flex items-center gap-1 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                            >
                              <CheckCircle2 className="h-3.5 w-3.5" />
                              Applied
                            </Link>
                          ) : available ? (
                            <Link
                              to={`/jobs/${job.id}/apply`}
                              className="rounded-xl bg-indigo-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
                            >
                              Apply Now
                            </Link>
                          ) : (
                            <button
                              type="button"
                              disabled
                              className="cursor-not-allowed rounded-xl bg-slate-200 px-3.5 py-1.5 text-xs font-semibold text-slate-500"
                            >
                              Unavailable
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
