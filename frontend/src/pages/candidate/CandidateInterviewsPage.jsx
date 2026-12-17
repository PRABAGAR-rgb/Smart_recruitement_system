import {
  AlertCircle,
  Building2,
  Calendar,
  Clock,
  Info,
  Loader2,
  MapPin,
  Users,
  Video,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { formatEnumLabel, getInterviewStatusBadge } from '../../utils/formatters';

function InterviewCard({ interview }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-start">
        <div>
          <div className="flex flex-wrap items-center gap-2.5">
            <h2 className="text-lg font-semibold text-slate-900">{interview.title}</h2>
            <span
              className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getInterviewStatusBadge(
                interview.status
              )}`}
            >
              {interview.status}
            </span>
          </div>
          <p className="mt-1 flex flex-wrap items-center gap-2 text-sm text-slate-600">
            <span className="font-medium text-slate-800">{interview.jobTitle}</span>
            <span>•</span>
            <span className="inline-flex items-center gap-1">
              <Building2 className="h-4 w-4 text-slate-400" />
              {interview.companyName}
            </span>
          </p>
        </div>
        <span className="inline-flex items-center gap-1.5 self-start rounded-xl bg-indigo-50 px-3 py-1.5 text-xs font-semibold text-indigo-700">
          <Video className="h-3.5 w-3.5" />
          {formatEnumLabel(interview.interviewType)}
        </span>
      </div>

      <div className="mt-4 grid gap-3 rounded-xl bg-slate-50 p-4 text-xs text-slate-700 sm:grid-cols-2">
        <div className="flex items-start gap-2">
          <Calendar className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
          <div>
            <p className="font-semibold text-slate-900">Date &amp; Time (IST)</p>
            <p>{interview.scheduledDisplay}</p>
          </div>
        </div>
        <div className="flex items-start gap-2">
          <Clock className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
          <div>
            <p className="font-semibold text-slate-900">Duration</p>
            <p>{interview.durationMinutes} minutes</p>
          </div>
        </div>
        {interview.meetingLinkOrLocation && (
          <div className="flex items-start gap-2 sm:col-span-2">
            <MapPin className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
            <div>
              <p className="font-semibold text-slate-900">Meeting Link / Location</p>
              {interview.meetingLinkOrLocation.startsWith('http') ? (
                <a
                  href={interview.meetingLinkOrLocation}
                  target="_blank"
                  rel="noreferrer"
                  className="font-medium text-indigo-600 underline hover:text-indigo-700"
                >
                  {interview.meetingLinkOrLocation}
                </a>
              ) : (
                <p>{interview.meetingLinkOrLocation}</p>
              )}
            </div>
          </div>
        )}
        {interview.interviewerNames?.length > 0 && (
          <div className="flex items-start gap-2 sm:col-span-2">
            <Users className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
            <div>
              <p className="font-semibold text-slate-900">Interviewers</p>
              <p>{interview.interviewerNames.join(', ')}</p>
            </div>
          </div>
        )}
      </div>

      {interview.candidateInstructions && (
        <div className="mt-4 flex items-start gap-2 rounded-xl border border-indigo-100 bg-indigo-50/50 p-3.5 text-xs text-slate-700">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-indigo-600" />
          <div>
            <span className="font-semibold text-slate-900">Instructions: </span>
            {interview.candidateInstructions}
          </div>
        </div>
      )}
    </div>
  );
}

export default function CandidateInterviewsPage() {
  const [interviews, setInterviews] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      try {
        const res = await recruitmentApi.listCandidateInterviews();
        if (active) setInterviews(res?.data || []);
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load your interviews.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  const upcoming = interviews.filter((i) => i.upcoming);
  const pastOrCancelled = interviews.filter((i) => !i.upcoming);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">My Interviews</h1>
          <p className="mt-1 text-sm text-slate-600">
            View your upcoming and past interview schedules, time zones, and joining instructions.
          </p>
        </div>

        <div className="mt-6">
          {loading ? (
            <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-14 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading interviews...
            </div>
          ) : error ? (
            <div className="flex items-center gap-2 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">
              <AlertCircle className="h-5 w-5 shrink-0" />
              <span>{error}</span>
            </div>
          ) : interviews.length === 0 ? (
            <div className="rounded-2xl border border-slate-200 bg-white px-6 py-14 text-center">
              <Calendar className="mx-auto h-10 w-10 text-slate-300" />
              <h2 className="mt-3 text-lg font-semibold text-slate-900">
                No interviews scheduled yet
              </h2>
              <p className="mt-1 text-sm text-slate-600">
                When a recruiter schedules an interview for one of your applications, it will
                appear here.
              </p>
            </div>
          ) : (
            <div className="space-y-8">
              <section>
                <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">
                  Upcoming Interviews ({upcoming.length})
                </h2>
                {upcoming.length === 0 ? (
                  <p className="mt-3 rounded-2xl border border-slate-200 bg-white p-5 text-sm text-slate-500">
                    No upcoming interviews scheduled.
                  </p>
                ) : (
                  <div className="mt-3 space-y-4">
                    {upcoming.map((interview) => (
                      <InterviewCard key={interview.id} interview={interview} />
                    ))}
                  </div>
                )}
              </section>

              {pastOrCancelled.length > 0 && (
                <section>
                  <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">
                    Past &amp; Cancelled Interviews ({pastOrCancelled.length})
                  </h2>
                  <div className="mt-3 space-y-4">
                    {pastOrCancelled.map((interview) => (
                      <InterviewCard key={interview.id} interview={interview} />
                    ))}
                  </div>
                </section>
              )}
            </div>
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
