import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Activity,
  CheckCircle2,
  Database,
  FileText,
  Search,
  ShieldCheck,
  Sparkles,
  Users,
  AlertTriangle,
  RefreshCw,
} from 'lucide-react';
import axiosClient from '../../api/axiosClient';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import { extractApiError } from '../../utils/apiError';

const PLATFORM_FEATURES = [
  {
    icon: FileText,
    title: 'PDF Resume Extraction',
    description: 'Powered by Apache PDFBox to extract readable text from uploaded PDF resumes cleanly.',
  },
  {
    icon: Sparkles,
    title: 'Transparent Skill Matching',
    description: 'Rule-based comparison highlighting matched skills, missing skills, and exact match %.',
  },
  {
    icon: Users,
    title: 'Role-Based Workspaces',
    description: 'Dedicated dashboards for Candidates, Recruiters/HR, and System Administrators.',
  },
  {
    icon: ShieldCheck,
    title: 'JWT Secured REST APIs',
    description: 'Stateless token authentication with BCrypt hashing and strict RBAC authorization.',
  },
];

const HOW_IT_WORKS_STEPS = [
  {
    step: '01',
    title: 'Create Profile & Upload Resume',
    description: 'Candidates register, upload a PDF resume, and review automatically detected skills.',
  },
  {
    step: '02',
    title: 'Discover & Apply to Jobs',
    description: 'Search roles by title, skill, company, or location and see skill match percentages upfront.',
  },
  {
    step: '03',
    title: 'Shortlist & Schedule Interviews',
    description: 'Recruiters sort applicants by match score, schedule interviews, and trigger email updates.',
  },
];

export default function HomePage() {
  const navigate = useNavigate();
  const [searchQuery, setSearchQuery] = useState('');
  const [health, setHealth] = useState(null);
  const [loadingHealth, setLoadingHealth] = useState(true);
  const [healthError, setHealthError] = useState('');

  const handleHeroSearch = (e) => {
    e.preventDefault();
    const trimmed = searchQuery.trim();
    navigate(trimmed ? `/jobs?q=${encodeURIComponent(trimmed)}` : '/jobs');
  };

  const fetchHealth = async () => {
    setLoadingHealth(true);
    setHealthError('');
    try {
      const response = await axiosClient.get('/health');
      setHealth(response.data?.data ?? null);
    } catch (err) {
      setHealth(null);
      const parsed = extractApiError(
        err,
        'Backend API unreachable. Start Spring Boot on port 8080 to verify Phase 1 connectivity.'
      );
      setHealthError(parsed.message);
    } finally {
      setLoadingHealth(false);
    }
  };

  useEffect(() => {
    fetchHealth();
  }, []);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="flex-1">
        {/* Hero Section */}
        <section className="relative overflow-hidden bg-gradient-to-br from-slate-900 via-indigo-950 to-slate-900 py-20 text-white">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="max-w-3xl">
              <span className="inline-flex items-center gap-2 rounded-full border border-indigo-400/30 bg-indigo-500/15 px-3.5 py-1 text-xs font-semibold tracking-wide text-indigo-200">
                <Activity className="h-3.5 w-3.5" />
                Smart Recruitment &amp; Applicant Tracking System
              </span>
              <h1 className="mt-5 text-4xl font-extrabold tracking-tight sm:text-5xl">
                Hire Smarter with Transparent Skill Matching &amp; Structured Workflows
              </h1>
              <p className="mt-4 text-lg text-slate-300">
                A full-stack recruitment platform connecting candidates and HR teams with PDF resume
                parsing, skill-gap visibility, interview scheduling, and real-time analytics.
              </p>

              {/* Live Search Bar */}
              <form
                onSubmit={handleHeroSearch}
                className="mt-8 rounded-2xl bg-white p-2 shadow-xl sm:flex sm:items-center sm:gap-2"
              >
                <div className="flex flex-1 items-center gap-2.5 px-3 py-2 text-slate-500">
                  <Search className="h-5 w-5 text-slate-400" />
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Search open jobs by title, skill, company, or department"
                    className="w-full bg-transparent text-sm text-slate-700 placeholder:text-slate-400 focus:outline-none"
                  />
                </div>
                <button
                  type="submit"
                  className="mt-2 w-full rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 sm:mt-0 sm:w-auto"
                >
                  Search Jobs
                </button>
              </form>
            </div>
          </div>
        </section>

        {/* Phase 1 Live Connectivity Verification Banner */}
        <section id="system-status" className="relative z-10 mx-auto mt-8 max-w-7xl px-4 sm:px-6 lg:px-8">
          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-md">
            <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
              <div className="flex items-start gap-3.5">
                <div className="rounded-xl bg-indigo-50 p-2.5 text-indigo-600">
                  <Database className="h-6 w-6" />
                </div>
                <div>
                  <h2 className="text-base font-semibold text-slate-900">
                    Phase 1 Live Stack Health Check
                  </h2>
                  <p className="text-sm text-slate-500">
                    Verifies React &rarr; Axios &rarr; Spring Boot API &rarr; MySQL database connectivity.
                  </p>
                </div>
              </div>

              <button
                type="button"
                onClick={fetchHealth}
                disabled={loadingHealth}
                className="inline-flex items-center gap-2 self-start rounded-lg border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-60 sm:self-auto"
              >
                <RefreshCw className={`h-3.5 w-3.5 ${loadingHealth ? 'animate-spin' : ''}`} />
                Re-check Connection
              </button>
            </div>

            <div className="mt-4 border-t border-slate-100 pt-4">
              {loadingHealth ? (
                <p className="text-sm text-slate-500">Checking backend &amp; database status...</p>
              ) : health ? (
                <div className="flex flex-wrap items-center gap-4 text-sm">
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-emerald-50 px-3 py-1 font-medium text-emerald-700">
                    <CheckCircle2 className="h-4 w-4" />
                    API Status: {health.status}
                  </span>
                  <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-3 py-1 font-medium text-indigo-700">
                    <Database className="h-4 w-4" />
                    Database: {health.databaseStatus} ({health.databaseProduct})
                  </span>
                  <span className="text-slate-500">Service: {health.application}</span>
                </div>
              ) : (
                <div className="flex items-center gap-2 rounded-lg bg-amber-50 px-4 py-3 text-sm text-amber-800">
                  <AlertTriangle className="h-4 w-4 shrink-0" />
                  <span>{healthError}</span>
                </div>
              )}
            </div>
          </div>
        </section>

        {/* Platform Features */}
        <section id="features" className="mx-auto max-w-7xl px-4 py-16 sm:px-6 lg:px-8">
          <div className="text-center">
            <h2 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Platform Features
            </h2>
            <p className="mt-2 text-slate-600">
              Engineered as a modular, secure, real-world Applicant Tracking System.
            </p>
          </div>

          <div className="mt-10 grid gap-6 sm:grid-cols-2 lg:grid-cols-4">
            {PLATFORM_FEATURES.map((feature) => {
              const Icon = feature.icon;
              return (
                <div
                  key={feature.title}
                  className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm transition hover:shadow-md"
                >
                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
                    <Icon className="h-5 w-5" />
                  </div>
                  <h3 className="mt-4 text-base font-semibold text-slate-900">{feature.title}</h3>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600">
                    {feature.description}
                  </p>
                </div>
              );
            })}
          </div>
        </section>

        {/* How It Works */}
        <section id="how-it-works" className="border-t border-slate-200 bg-white py-16">
          <div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
            <div className="text-center">
              <h2 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
                How It Works
              </h2>
              <p className="mt-2 text-slate-600">
                From resume upload to final interview in three structured steps.
              </p>
            </div>

            <div className="mt-10 grid gap-8 md:grid-cols-3">
              {HOW_IT_WORKS_STEPS.map((item) => (
                <div key={item.step} className="rounded-2xl bg-slate-50 p-6">
                  <span className="text-sm font-bold text-indigo-600">STEP {item.step}</span>
                  <h3 className="mt-2 text-lg font-semibold text-slate-900">{item.title}</h3>
                  <p className="mt-2 text-sm text-slate-600">{item.description}</p>
                </div>
              ))}
            </div>
          </div>
        </section>
      </main>

      <Footer />
    </div>
  );
}
