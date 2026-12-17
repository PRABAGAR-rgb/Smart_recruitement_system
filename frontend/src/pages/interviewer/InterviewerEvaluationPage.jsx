import {
  AlertCircle,
  CheckCircle2,
  ClipboardCheck,
  Loader2,
  Lock,
  Save,
  Send,
  Star,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import { formatDateTime, formatEnumLabel, getRecommendationBadge } from '../../utils/formatters';
import { getMyFeedbackForInterview } from '../../utils/interviewerHelpers';

const RATING_FIELDS = [
  ['technicalRating', 'Technical Skills Rating (1–5)'],
  ['communicationRating', 'Communication Rating (1–5)'],
  ['problemSolvingRating', 'Problem Solving Rating (1–5)'],
  ['jobKnowledgeRating', 'Job Knowledge Rating (1–5)'],
  ['overallRating', 'Overall Rating (1–5) *'],
];

const RECOMMENDATIONS = [
  {
    value: 'SELECT',
    label: 'SELECT',
    desc: 'Recommend moving candidate forward',
    activeClasses: 'border-emerald-500 bg-emerald-50 text-emerald-900',
  },
  {
    value: 'HOLD',
    label: 'HOLD',
    desc: 'Needs further panel review / undecided',
    activeClasses: 'border-amber-500 bg-amber-50 text-amber-900',
  },
  {
    value: 'REJECT',
    label: 'REJECT',
    desc: 'Do not proceed with this candidate',
    activeClasses: 'border-rose-500 bg-rose-50 text-rose-900',
  },
];

const EMPTY_FORM = {
  technicalRating: 4,
  communicationRating: 4,
  problemSolvingRating: 4,
  jobKnowledgeRating: 4,
  overallRating: 4,
  recommendation: 'SELECT',
  strengths: '',
  concerns: '',
  summaryComments: '',
};

export default function InterviewerEvaluationPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [interview, setInterview] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [savingMode, setSavingMode] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadInterview = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.getInterviewDetail(id);
      const data = res?.data || null;
      setInterview(data);
      const existing = getMyFeedbackForInterview(data, user?.id);
      if (existing) {
        setForm({
          technicalRating: existing.technicalRating ?? 4,
          communicationRating: existing.communicationRating ?? 4,
          problemSolvingRating: existing.problemSolvingRating ?? 4,
          jobKnowledgeRating: existing.jobKnowledgeRating ?? 4,
          overallRating: existing.overallRating ?? 4,
          recommendation: existing.recommendation || 'SELECT',
          strengths: existing.strengths || '',
          concerns: existing.concerns || '',
          summaryComments: existing.summaryComments || '',
        });
      } else {
        setForm(EMPTY_FORM);
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to load interview evaluation.').message);
    } finally {
      setLoading(false);
    }
  }, [id, user?.id]);

  useEffect(() => {
    loadInterview();
  }, [loadInterview]);

  const myFeedback = getMyFeedbackForInterview(interview, user?.id);
  const isLocked = myFeedback?.status === 'SUBMITTED';
  const isCancelled = interview?.status === 'CANCELLED';

  const handleSave = async (isDraft) => {
    if (!interview || isLocked || isCancelled) return;
    setError('');
    setNotice('');

    if (!isDraft) {
      if (!form.recommendation) {
        setError('Please choose a recommendation (SELECT, HOLD, or REJECT).');
        return;
      }
      if (!form.summaryComments.trim() || form.summaryComments.trim().length < 5) {
        setError('Interview notes must be at least 5 characters before submitting.');
        return;
      }
    }

    setSavingMode(isDraft ? 'draft' : 'submit');
    try {
      const res = await recruitmentApi.submitInterviewFeedback(interview.id, {
        overallRating: Number(form.overallRating),
        technicalRating: Number(form.technicalRating),
        communicationRating: Number(form.communicationRating),
        problemSolvingRating: Number(form.problemSolvingRating),
        jobKnowledgeRating: Number(form.jobKnowledgeRating),
        recommendation: form.recommendation,
        strengths: form.strengths.trim() || null,
        concerns: form.concerns.trim() || null,
        summaryComments: form.summaryComments.trim() || null,
        draft: isDraft,
      });
      if (res?.data) {
        setInterview(res.data);
      }
      setNotice(
        isDraft
          ? 'Draft evaluation saved. You can continue editing until you click Submit Feedback.'
          : 'Interview evaluation submitted and recruitment team notified. Feedback is now locked.'
      );
    } catch (err) {
      setError(extractApiError(err, 'Unable to save interview evaluation.').message);
    } finally {
      setSavingMode('');
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-4xl flex-1 space-y-6 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to={`/interviewer/interviews/${id}`}
            className="text-sm font-semibold text-indigo-600 hover:text-indigo-700"
          >
            &larr; Back to Interview Details
          </Link>
        </div>

        {loading ? (
          <div className="flex items-center justify-center rounded-2xl border border-slate-200 bg-white py-16 text-sm text-slate-500">
            <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
            Loading evaluation form...
          </div>
        ) : !interview ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-8 text-center text-sm text-slate-600">
            {error || 'Interview not found.'}
          </div>
        ) : (
          <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
            <div className="flex flex-wrap items-start justify-between gap-3 border-b border-slate-100 pb-5">
              <div>
                <span className="inline-flex items-center gap-1.5 rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700">
                  <ClipboardCheck className="h-3.5 w-3.5" />
                  Candidate Interview Evaluation
                </span>
                <h1 className="mt-2 text-2xl font-bold text-slate-900">
                  {interview.candidateName}
                </h1>
                <p className="mt-1 text-sm text-slate-600">
                  {interview.title} ({formatEnumLabel(interview.roundType)}) • {interview.jobTitle} —{' '}
                  {interview.companyName}
                </p>
              </div>
              <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-3 py-1 text-xs font-semibold text-amber-800">
                <Lock className="h-3.5 w-3.5" />
                Private to Recruitment Staff
              </span>
            </div>

            {error && (
              <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}

            {notice && (
              <div className="mt-5 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{notice}</span>
              </div>
            )}

            {isCancelled && (
              <div className="mt-5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-medium text-rose-700">
                This interview has been cancelled; feedback cannot be submitted.
              </div>
            )}

            {isLocked && (
              <div className="mt-5 flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-xs text-emerald-800">
                <div className="flex items-center gap-2 font-medium">
                  <Lock className="h-4 w-4 shrink-0" />
                  <span>
                    Evaluation submitted on {formatDateTime(myFeedback.submittedAt)} and locked to
                    preserve audit integrity.
                  </span>
                </div>
                {myFeedback.recommendation && (
                  <span
                    className={`rounded-full border px-2.5 py-0.5 text-[11px] font-semibold ${getRecommendationBadge(
                      myFeedback.recommendation
                    )}`}
                  >
                    {formatEnumLabel(myFeedback.recommendation)}
                  </span>
                )}
              </div>
            )}

            <div className="mt-6 space-y-6">
              {/* Ratings */}
              <div className="grid gap-4 sm:grid-cols-2">
                {RATING_FIELDS.map(([field, label]) => (
                  <div
                    key={field}
                    className="rounded-xl border border-slate-200 bg-slate-50/70 p-4"
                  >
                    <div className="flex items-center justify-between">
                      <label className="text-xs font-semibold text-slate-700">{label}</label>
                      <span className="text-xs font-bold text-indigo-700">{form[field]} / 5</span>
                    </div>
                    <div className="mt-2.5 flex items-center gap-2">
                      {[1, 2, 3, 4, 5].map((score) => {
                        const active = Number(form[field]) >= score;
                        return (
                          <button
                            key={score}
                            type="button"
                            disabled={isLocked || isCancelled || Boolean(savingMode)}
                            onClick={() => setForm((prev) => ({ ...prev, [field]: score }))}
                            className={`flex h-9 w-9 items-center justify-center rounded-lg border text-xs font-semibold transition ${
                              active
                                ? 'border-indigo-500 bg-indigo-600 text-white'
                                : 'border-slate-300 bg-white text-slate-500 hover:border-indigo-300'
                            } disabled:cursor-not-allowed disabled:opacity-75`}
                          >
                            <Star className={`h-3.5 w-3.5 ${active ? 'fill-current' : ''}`} />
                          </button>
                        );
                      })}
                    </div>
                  </div>
                ))}
              </div>

              {/* Recommendation */}
              <div>
                <label className="block text-sm font-semibold text-slate-800">
                  Recommendation *
                </label>
                <div className="mt-2 grid gap-3 sm:grid-cols-3">
                  {RECOMMENDATIONS.map((rec) => {
                    const selected = form.recommendation === rec.value;
                    return (
                      <button
                        key={rec.value}
                        type="button"
                        disabled={isLocked || isCancelled || Boolean(savingMode)}
                        onClick={() => setForm((prev) => ({ ...prev, recommendation: rec.value }))}
                        className={`rounded-xl border p-3.5 text-left transition ${
                          selected
                            ? rec.activeClasses
                            : 'border-slate-200 bg-white text-slate-700 hover:border-slate-300'
                        } disabled:cursor-not-allowed disabled:opacity-75`}
                      >
                        <p className="text-sm font-bold">{rec.label}</p>
                        <p className="mt-0.5 text-xs opacity-80">{rec.desc}</p>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Strengths & Weaknesses */}
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Strengths</label>
                  <textarea
                    rows={4}
                    disabled={isLocked || isCancelled || Boolean(savingMode)}
                    value={form.strengths}
                    onChange={(e) => setForm((prev) => ({ ...prev, strengths: e.target.value }))}
                    placeholder="Key technical, architectural, or communication strengths..."
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200 disabled:bg-slate-50"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">
                    Weaknesses / Areas of Concern
                  </label>
                  <textarea
                    rows={4}
                    disabled={isLocked || isCancelled || Boolean(savingMode)}
                    value={form.concerns}
                    onChange={(e) => setForm((prev) => ({ ...prev, concerns: e.target.value }))}
                    placeholder="Skill gaps, risks, or follow-up topics for subsequent rounds..."
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200 disabled:bg-slate-50"
                  />
                </div>
              </div>

              {/* Interview Notes */}
              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Interview Notes / Summary Comments *
                </label>
                <textarea
                  rows={5}
                  disabled={isLocked || isCancelled || Boolean(savingMode)}
                  value={form.summaryComments}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, summaryComments: e.target.value }))
                  }
                  placeholder="Provide detailed interview observations supporting your recommendation..."
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200 disabled:bg-slate-50"
                />
              </div>

              {!isLocked && !isCancelled && (
                <div className="flex flex-wrap items-center justify-end gap-3 border-t border-slate-100 pt-5">
                  <button
                    type="button"
                    disabled={Boolean(savingMode)}
                    onClick={() => handleSave(true)}
                    className="inline-flex items-center gap-2 rounded-xl border border-slate-300 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
                  >
                    {savingMode === 'draft' ? (
                      <Loader2 className="h-4 w-4 animate-spin" />
                    ) : (
                      <Save className="h-4 w-4" />
                    )}
                    Save Draft
                  </button>
                  <button
                    type="button"
                    disabled={Boolean(savingMode)}
                    onClick={() => handleSave(false)}
                    className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-700 disabled:opacity-60"
                  >
                    {savingMode === 'submit' ? (
                      <Loader2 className="h-4 w-4 animate-spin" />
                    ) : (
                      <Send className="h-4 w-4" />
                    )}
                    Submit Feedback
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </main>

      <Footer />
    </div>
  );
}
