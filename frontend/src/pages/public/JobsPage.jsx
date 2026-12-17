import {
  AlertCircle,
  Bookmark,
  Briefcase,
  Building2,
  Calendar,
  CheckCircle2,
  Filter,
  Loader2,
  MapPin,
  Search,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import JobPreviewModal from '../../components/candidate/JobPreviewModal';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDate, formatEnumLabel, formatSalaryRange } from '../../utils/formatters';

export default function JobsPage() {
  const { isAuthenticated, user } = useAuth();
  const isCandidate = isAuthenticated && user?.role === 'CANDIDATE';
  const [searchParams, setSearchParams] = useSearchParams();
  const [filters, setFilters] = useState({
    q: searchParams.get('q') || '',
    location: searchParams.get('location') || '',
    department: searchParams.get('department') || '',
    employmentType: searchParams.get('employmentType') || '',
    workMode: searchParams.get('workMode') || '',
    maxExperience: searchParams.get('maxExperience') || '',
    skill: searchParams.get('skill') || '',
  });
  const [jobs, setJobs] = useState([]);
  const [savedJobIds, setSavedJobIds] = useState(() => new Set());
  const [appliedJobIds, setAppliedJobIds] = useState(() => new Set());
  const [savingJobId, setSavingJobId] = useState(null);
  const [saveNotice, setSaveNotice] = useState('');
  const [previewJobId, setPreviewJobId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchJobs = useCallback(async (activeFilters) => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listPublishedJobs(activeFilters);
      setJobs(res?.data || []);
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to load open jobs.');
      setError(parsed.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    fetchJobs({
      q: searchParams.get('q') || '',
      location: searchParams.get('location') || '',
      department: searchParams.get('department') || '',
      employmentType: searchParams.get('employmentType') || '',
      workMode: searchParams.get('workMode') || '',
      maxExperience: searchParams.get('maxExperience') || '',
      skill: searchParams.get('skill') || '',
    });
  }, [searchParams, fetchJobs]);

  useEffect(() => {
    if (!isCandidate) {
      setSavedJobIds(new Set());
      setAppliedJobIds(new Set());
      return;
    }
    let active = true;
    Promise.all([
      recruitmentApi.listSavedJobs(),
      recruitmentApi.listCandidateApplications(),
    ])
      .then(([savedRes, appsRes]) => {
        if (active) {
          setSavedJobIds(new Set((savedRes?.data || []).map((item) => item.job.id)));
          setAppliedJobIds(new Set((appsRes?.data || []).map((app) => app.jobId)));
        }
      })
      .catch(() => {
        // Non-fatal on job listing
      });
    return () => {
      active = false;
    };
  }, [isCandidate]);

  const handleToggleSave = async (e, job) => {
    e.preventDefault();
    e.stopPropagation();
    if (!isCandidate || savingJobId === job.id) return;
    setSavingJobId(job.id);
    setError('');
    setSaveNotice('');
    try {
      if (savedJobIds.has(job.id)) {
        await recruitmentApi.removeSavedJob(job.id);
        setSavedJobIds((prev) => {
          const next = new Set(prev);
          next.delete(job.id);
          return next;
        });
        setSaveNotice(`Removed "${job.title}" from Saved Jobs.`);
      } else {
        await recruitmentApi.saveJob(job.id);
        setSavedJobIds((prev) => new Set(prev).add(job.id));
        setSaveNotice(`Saved "${job.title}" to your Saved Jobs.`);
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to update saved jobs.').message);
    } finally {
      setSavingJobId(null);
    }
  };

  const handleSearch = (e) => {
    e.preventDefault();
    const nextParams = {};
    Object.entries(filters).forEach(([k, v]) => {
      if (v.trim()) nextParams[k] = v.trim();
    });
    setSearchParams(nextParams);
  };

  const handleReset = () => {
    const empty = {
      q: '',
      location: '',
      department: '',
      employmentType: '',
      workMode: '',
      maxExperience: '',
      skill: '',
    };
    setFilters(empty);
    setSearchParams({});
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 p-8 text-white shadow-md">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
            Explore Open Opportunities
          </h1>
          <p className="mt-2 max-w-2xl text-sm text-slate-300">
            Search published roles by title, skill, department, location, or work mode.
          </p>

          <form onSubmit={handleSearch} className="mt-6 grid gap-3 rounded-2xl bg-white p-3 text-slate-900 shadow-lg md:grid-cols-12">
            <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 md:col-span-4">
              <Search className="h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={filters.q}
                onChange={(e) => setFilters((p) => ({ ...p, q: e.target.value }))}
                placeholder="Job title, company, keyword..."
                className="w-full bg-transparent text-sm focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 md:col-span-3">
              <MapPin className="h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={filters.location}
                onChange={(e) => setFilters((p) => ({ ...p, location: e.target.value }))}
                placeholder="Location"
                className="w-full bg-transparent text-sm focus:outline-none"
              />
            </div>

            <div className="flex items-center gap-2 rounded-xl border border-slate-200 px-3 py-2 md:col-span-3">
              <Filter className="h-4 w-4 text-slate-400" />
              <input
                type="text"
                value={filters.skill}
                onChange={(e) => setFilters((p) => ({ ...p, skill: e.target.value }))}
                placeholder="Required skill (e.g. Java)"
                className="w-full bg-transparent text-sm focus:outline-none"
              />
            </div>

            <button
              type="submit"
              className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-700 md:col-span-2"
            >
              Search Jobs
            </button>

            <div className="grid gap-3 pt-1 md:col-span-12 md:grid-cols-5">
              <input
                type="text"
                value={filters.department}
                onChange={(e) => setFilters((p) => ({ ...p, department: e.target.value }))}
                placeholder="Department (e.g. Engineering)"
                className="rounded-xl border border-slate-200 px-3 py-2 text-sm focus:outline-none"
              />
              <select
                value={filters.employmentType}
                onChange={(e) => setFilters((p) => ({ ...p, employmentType: e.target.value }))}
                className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none"
              >
                <option value="">All Job Types</option>
                <option value="FULL_TIME">Full Time</option>
                <option value="PART_TIME">Part Time</option>
                <option value="CONTRACT">Contract</option>
                <option value="INTERNSHIP">Internship</option>
              </select>
              <select
                value={filters.workMode}
                onChange={(e) => setFilters((p) => ({ ...p, workMode: e.target.value }))}
                className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm focus:outline-none"
              >
                <option value="">All Work Modes</option>
                <option value="ONSITE">Onsite</option>
                <option value="REMOTE">Remote</option>
                <option value="HYBRID">Hybrid</option>
              </select>
              <input
                type="number"
                min={0}
                max={40}
                value={filters.maxExperience}
                onChange={(e) => setFilters((p) => ({ ...p, maxExperience: e.target.value }))}
                placeholder="Max Experience (yrs)"
                className="rounded-xl border border-slate-200 px-3 py-2 text-sm focus:outline-none"
              />
              <button
                type="button"
                onClick={handleReset}
                className="rounded-xl border border-slate-200 px-3 py-2 text-sm font-medium text-slate-600 transition hover:bg-slate-50"
              >
                Clear Filters
              </button>
            </div>
          </form>
        </div>

        <div className="mt-8">
          {saveNotice && (
            <div className="mb-5 flex items-center justify-between gap-3 rounded-2xl border border-emerald-200 bg-emerald-50 px-5 py-3 text-sm text-emerald-800">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 shrink-0" />
                <span>{saveNotice}</span>
              </div>
              {isCandidate && (
                <Link to="/candidate/saved-jobs" className="text-xs font-semibold underline">
                  View Saved Jobs
                </Link>
              )}
            </div>
          )}

          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading published jobs...
            </div>
          ) : error ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error}</span>
            </div>
          ) : jobs.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Briefcase className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">No matching open jobs</h2>
              <p className="mt-1 text-sm text-slate-600">
                Try adjusting your search keywords or clearing filters.
              </p>
            </div>
          ) : (
            <div className="grid gap-5 md:grid-cols-2">
              {jobs.map((job) => {
                const salary = formatSalaryRange(
                  job.minSalary,
                  job.maxSalary,
                  job.currency || '',
                  job.salaryPeriod || ''
                );
                const todayIso = new Date().toISOString().slice(0, 10);
                const isExpired = Boolean(job.applicationDeadline && job.applicationDeadline < todayIso);
                const isUnavailable = job.status !== 'OPEN' || isExpired;
                const isSaved = savedJobIds.has(job.id);
                const isApplied = appliedJobIds.has(job.id);

                return (
                  <article
                    key={job.id}
                    onClick={() => setPreviewJobId(job.id)}
                    className="group flex cursor-pointer flex-col justify-between rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:border-indigo-300 hover:shadow-md"
                  >
                    <div>
                      <div className="flex items-start justify-between gap-3">
                        <div>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              setPreviewJobId(job.id);
                            }}
                            className="text-left text-lg font-semibold text-slate-900 group-hover:text-indigo-600 focus:outline-none focus:underline"
                          >
                            {job.title}
                          </button>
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
                        <span className="shrink-0 rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                          {formatEnumLabel(job.workMode)}
                        </span>
                      </div>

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
                          {job.requiredSkills.length > 5 && (
                            <span className="rounded-lg bg-slate-100 px-2.5 py-1 text-xs text-slate-500">
                              +{job.requiredSkills.length - 5} more
                            </span>
                          )}
                        </div>
                      )}
                    </div>

                    <div className="mt-5 border-t border-slate-100 pt-4">
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
                        <div className="flex flex-wrap items-center gap-3">
                          <span className="inline-flex items-center gap-1">
                            <MapPin className="h-3.5 w-3.5" />
                            {job.location}
                          </span>
                          <span>{formatEnumLabel(job.employmentType)}</span>
                          <span>{job.minExperience}+ yrs exp</span>
                          {salary && <span className="font-medium text-slate-700">{salary}</span>}
                        </div>
                        {job.applicationDeadline && (
                          <span
                            className={`inline-flex items-center gap-1 ${
                              isExpired ? 'font-semibold text-rose-600' : ''
                            }`}
                          >
                            <Calendar className="h-3.5 w-3.5" />
                            {isExpired ? 'Expired ' : 'Closes '}
                            {formatDate(job.applicationDeadline)}
                          </span>
                        )}
                      </div>

                      <div className="mt-4 flex flex-wrap items-center justify-between gap-2">
                        {isCandidate ? (
                          <button
                            type="button"
                            onClick={(e) => handleToggleSave(e, job)}
                            disabled={savingJobId === job.id || (isUnavailable && !isSaved)}
                            className={`inline-flex items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold transition ${
                              isSaved
                                ? 'border-indigo-300 bg-indigo-50 text-indigo-700 hover:bg-indigo-100'
                                : 'border-slate-200 bg-white text-slate-700 hover:border-indigo-200 hover:text-indigo-600 disabled:opacity-50'
                            }`}
                          >
                            <Bookmark className={`h-3.5 w-3.5 ${isSaved ? 'fill-current' : ''}`} />
                            {isSaved ? 'Saved' : 'Save job'}
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              setPreviewJobId(job.id);
                            }}
                            className="text-xs font-semibold text-slate-600 hover:text-indigo-600"
                          >
                            View details &rarr;
                          </button>
                        )}

                        {isApplied ? (
                          <Link
                            to="/candidate/applications"
                            onClick={(e) => e.stopPropagation()}
                            className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-1.5 text-xs font-semibold text-emerald-700 hover:bg-emerald-100"
                          >
                            <CheckCircle2 className="h-3.5 w-3.5" />
                            Applied
                          </Link>
                        ) : isUnavailable ? (
                          <span className="inline-flex items-center rounded-xl bg-slate-100 px-3.5 py-1.5 text-xs font-semibold text-slate-500">
                            {isExpired ? 'Expired' : 'Closed'}
                          </span>
                        ) : (
                          <Link
                            to={`/jobs/${job.id}/apply`}
                            onClick={(e) => e.stopPropagation()}
                            className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-4 py-1.5 text-xs font-semibold text-white transition hover:bg-indigo-700"
                          >
                            Apply Now
                          </Link>
                        )}
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
        </div>
      </main>

      <JobPreviewModal
        jobId={previewJobId}
        isCandidate={isCandidate}
        isSaved={previewJobId ? savedJobIds.has(previewJobId) : false}
        isApplied={previewJobId ? appliedJobIds.has(previewJobId) : false}
        savingBookmark={savingJobId === previewJobId}
        onToggleSave={handleToggleSave}
        onClose={() => setPreviewJobId(null)}
      />

      <Footer />
    </div>
  );
}
