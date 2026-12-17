import { AlertCircle, CheckCircle2, Loader2, ShieldCheck } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import { getRoleDashboardPath, saveAuthSession } from '../../utils/authStorage';

export default function AcceptInvitationPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';

  const [details, setDetails] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [fullName, setFullName] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    async function load() {
      if (!token) {
        setError('Missing invitation token.');
        setLoading(false);
        return;
      }
      try {
        const res = await recruitmentApi.getInvitationDetails(token);
        if (!active) return;
        setDetails(res.data);
        setFullName(res.data?.fullName || '');
      } catch (err) {
        if (!active) return;
        setError(extractApiError(err, 'Unable to load invitation details.').message);
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [token]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const res = await recruitmentApi.acceptInvitation(token, {
        fullName: fullName.trim(),
        password,
      });
      if (res?.data?.accessToken && res?.data?.user) {
        saveAuthSession(res.data.accessToken, res.data.user);
        window.location.assign(getRoleDashboardPath(res.data.user.role));
      }
    } catch (err) {
      setError(extractApiError(err, 'Unable to accept invitation.').message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />
      <main className="mx-auto flex w-full max-w-md flex-1 items-center px-4 py-12">
        <div className="w-full rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div className="flex items-center gap-2 text-indigo-600">
            <ShieldCheck className="h-5 w-5" />
            <h1 className="text-lg font-bold text-slate-900">Accept Team Invitation</h1>
          </div>

          {loading ? (
            <div className="mt-6 flex items-center gap-2 text-sm text-slate-600">
              <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
              Verifying invitation...
            </div>
          ) : error && !details ? (
            <div className="mt-4 space-y-4">
              <div className="flex items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-800">
                <AlertCircle className="h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
              <Link to="/login" className="inline-block text-sm font-semibold text-indigo-600 hover:underline">
                Return to Sign In
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="mt-4 space-y-4">
              <div className="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700">
                <div>
                  <strong>Company:</strong> {details.companyName}
                </div>
                <div className="mt-1">
                  <strong>Email:</strong> {details.email}
                </div>
                <div className="mt-1">
                  <strong>Assigned Role:</strong> {details.role}
                </div>
              </div>

              {details.status !== 'PENDING' ? (
                <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 px-3 py-2.5 text-sm text-amber-800">
                  <AlertCircle className="h-4 w-4 shrink-0" />
                  <span>This invitation is {details.status.toLowerCase()} and cannot be accepted.</span>
                </div>
              ) : (
                <>
                  {error && (
                    <div className="flex items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-3 py-2.5 text-sm text-rose-800">
                      <AlertCircle className="h-4 w-4 shrink-0" />
                      <span>{error}</span>
                    </div>
                  )}
                  <div>
                    <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                      Full Name *
                    </label>
                    <input
                      type="text"
                      required
                      value={fullName}
                      onChange={(e) => setFullName(e.target.value)}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                    />
                  </div>
                  <div>
                    <label className="mb-1 block text-xs font-semibold uppercase tracking-wide text-slate-600">
                      Password (min 8 chars) *
                    </label>
                    <input
                      type="password"
                      required
                      minLength={8}
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm text-slate-800 focus:border-indigo-500 focus:outline-none"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={submitting}
                    className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                  >
                    {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : <CheckCircle2 className="h-4 w-4" />}
                    Activate Account
                  </button>
                </>
              )}
            </form>
          )}
        </div>
      </main>
      <Footer />
    </div>
  );
}
