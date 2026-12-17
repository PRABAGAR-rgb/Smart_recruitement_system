import {
  AlertCircle,
  Bell,
  CheckCircle2,
  KeyRound,
  Loader2,
  Save,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';

export default function CandidateAccountSettingsPage() {
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordMsg, setPasswordMsg] = useState({ error: '', success: '' });

  const [prefs, setPrefs] = useState({
    notifyApplicationUpdates: true,
    notifyInterviewInvites: true,
    notifyRecruiterMessages: true,
  });
  const [loadingPrefs, setLoadingPrefs] = useState(true);
  const [savingPrefs, setSavingPrefs] = useState(false);
  const [prefsMsg, setPrefsMsg] = useState({ error: '', success: '' });

  useEffect(() => {
    let active = true;
    async function load() {
      setLoadingPrefs(true);
      try {
        const res = await recruitmentApi.getNotificationPreferences();
        if (active && res?.data) {
          setPrefs({
            notifyApplicationUpdates: Boolean(res.data.notifyApplicationUpdates),
            notifyInterviewInvites: Boolean(res.data.notifyInterviewInvites),
            notifyRecruiterMessages: Boolean(res.data.notifyRecruiterMessages),
          });
        }
      } catch (err) {
        if (active) {
          setPrefsMsg({
            error: extractApiError(err, 'Unable to load notification preferences.').message,
            success: '',
          });
        }
      } finally {
        if (active) setLoadingPrefs(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, []);

  const handlePasswordSubmit = async (e) => {
    e.preventDefault();
    setPasswordMsg({ error: '', success: '' });

    if (passwordForm.newPassword.length < 8) {
      setPasswordMsg({ error: 'New password must be at least 8 characters.', success: '' });
      return;
    }
    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      setPasswordMsg({ error: 'New password and confirmation do not match.', success: '' });
      return;
    }

    setSavingPassword(true);
    try {
      await recruitmentApi.changeCandidatePassword(passwordForm);
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
      setPasswordMsg({ error: '', success: 'Your password has been updated securely.' });
    } catch (err) {
      setPasswordMsg({
        error: extractApiError(err, 'Unable to update password.').message,
        success: '',
      });
    } finally {
      setSavingPassword(false);
    }
  };

  const handlePrefsSubmit = async (e) => {
    e.preventDefault();
    setPrefsMsg({ error: '', success: '' });
    setSavingPrefs(true);
    try {
      const res = await recruitmentApi.updateNotificationPreferences(prefs);
      if (res?.data) {
        setPrefs({
          notifyApplicationUpdates: Boolean(res.data.notifyApplicationUpdates),
          notifyInterviewInvites: Boolean(res.data.notifyInterviewInvites),
          notifyRecruiterMessages: Boolean(res.data.notifyRecruiterMessages),
        });
      }
      setPrefsMsg({ error: '', success: 'Notification preferences saved.' });
    } catch (err) {
      setPrefsMsg({
        error: extractApiError(err, 'Unable to save preferences.').message,
        success: '',
      });
    } finally {
      setSavingPrefs(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-4xl flex-1 space-y-8 px-4 py-10 sm:px-6 lg:px-8">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Account Settings</h1>
          <p className="mt-1 text-sm text-slate-600">
            Update your account password and choose which notifications you want to receive.
          </p>
        </div>

        {/* Password Update Section */}
        <section className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
              <KeyRound className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900">Change Password</h2>
              <p className="text-xs text-slate-500">
                Use at least 8 characters with a mix of letters, numbers, and symbols.
              </p>
            </div>
          </div>

          {passwordMsg.error && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{passwordMsg.error}</span>
            </div>
          )}

          {passwordMsg.success && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{passwordMsg.success}</span>
            </div>
          )}

          <form onSubmit={handlePasswordSubmit} className="mt-6 space-y-4">
            <div>
              <label className="block text-sm font-medium text-slate-700">Current Password</label>
              <input
                type="password"
                required
                autoComplete="current-password"
                value={passwordForm.currentPassword}
                onChange={(e) =>
                  setPasswordForm((p) => ({ ...p, currentPassword: e.target.value }))
                }
                className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
              />
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div>
                <label className="block text-sm font-medium text-slate-700">New Password</label>
                <input
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={passwordForm.newPassword}
                  onChange={(e) =>
                    setPasswordForm((p) => ({ ...p, newPassword: e.target.value }))
                  }
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Confirm New Password
                </label>
                <input
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={passwordForm.confirmPassword}
                  onChange={(e) =>
                    setPasswordForm((p) => ({ ...p, confirmPassword: e.target.value }))
                  }
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
              </div>
            </div>

            <div className="flex justify-end pt-2">
              <button
                type="submit"
                disabled={savingPassword}
                className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:opacity-60"
              >
                {savingPassword ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <Save className="h-4 w-4" />
                )}
                {savingPassword ? 'Updating...' : 'Update Password'}
              </button>
            </div>
          </form>
        </section>

        {/* Notification Preferences Section */}
        <section className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
              <Bell className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-lg font-bold text-slate-900">Notification Preferences</h2>
              <p className="text-xs text-slate-500">
                Control which hiring activity updates create in-app alerts on your account.
              </p>
            </div>
          </div>

          {prefsMsg.error && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{prefsMsg.error}</span>
            </div>
          )}

          {prefsMsg.success && (
            <div className="mt-5 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{prefsMsg.success}</span>
            </div>
          )}

          {loadingPrefs ? (
            <div className="flex items-center justify-center py-8 text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading notification preferences...
            </div>
          ) : (
            <form onSubmit={handlePrefsSubmit} className="mt-6 space-y-4">
              <label className="flex items-start justify-between gap-4 rounded-xl border border-slate-200 p-4">
                <div>
                  <p className="text-sm font-semibold text-slate-900">Application Status Updates</p>
                  <p className="text-xs text-slate-500">
                    Notify me when my application moves between Submitted, Under Review, Shortlisted,
                    Interview, or Rejected.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={prefs.notifyApplicationUpdates}
                  onChange={(e) =>
                    setPrefs((p) => ({ ...p, notifyApplicationUpdates: e.target.checked }))
                  }
                  className="mt-1 h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
              </label>

              <label className="flex items-start justify-between gap-4 rounded-xl border border-slate-200 p-4">
                <div>
                  <p className="text-sm font-semibold text-slate-900">
                    Interview Invitations &amp; Schedule Changes
                  </p>
                  <p className="text-xs text-slate-500">
                    Notify me when recruiters schedule, reschedule, or cancel an interview round.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={prefs.notifyInterviewInvites}
                  onChange={(e) =>
                    setPrefs((p) => ({ ...p, notifyInterviewInvites: e.target.checked }))
                  }
                  className="mt-1 h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
              </label>

              <label className="flex items-start justify-between gap-4 rounded-xl border border-slate-200 p-4">
                <div>
                  <p className="text-sm font-semibold text-slate-900">
                    Recruiter &amp; Platform Messages
                  </p>
                  <p className="text-xs text-slate-500">
                    Receive direct messages and general recruitment notifications.
                  </p>
                </div>
                <input
                  type="checkbox"
                  checked={prefs.notifyRecruiterMessages}
                  onChange={(e) =>
                    setPrefs((p) => ({ ...p, notifyRecruiterMessages: e.target.checked }))
                  }
                  className="mt-1 h-4 w-4 rounded border-slate-300 text-indigo-600 focus:ring-indigo-500"
                />
              </label>

              <div className="flex justify-end pt-2">
                <button
                  type="submit"
                  disabled={savingPrefs}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-indigo-700 disabled:opacity-60"
                >
                  {savingPrefs ? (
                    <Loader2 className="h-4 w-4 animate-spin" />
                  ) : (
                    <Save className="h-4 w-4" />
                  )}
                  {savingPrefs ? 'Saving...' : 'Save Preferences'}
                </button>
              </div>
            </form>
          )}
        </section>
      </main>

      <Footer />
    </div>
  );
}
