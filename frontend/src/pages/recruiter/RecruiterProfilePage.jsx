import { AlertCircle, Building2, CheckCircle2, Loader2, Save } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { profileApi } from '../../api/profileApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import ProfileAvatarEditor from '../../components/common/ProfileAvatarEditor';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';

export default function RecruiterProfilePage() {
  const { refreshUser, updateProfilePicture } = useAuth();
  const [form, setForm] = useState({
    fullName: '',
    jobTitle: '',
    phone: '',
    department: '',
  });
  const [email, setEmail] = useState('');
  const [profilePicture, setProfilePicture] = useState('');
  const [company, setCompany] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const applyProfileData = useCallback(
    (data) => {
      if (!data) return;
      setEmail(data.email || '');
      const nextPic = data.profilePicture || '';
      setProfilePicture(nextPic);
      updateProfilePicture(nextPic);
      setCompany(data.company || null);
      setForm({
        fullName: data.fullName || '',
        jobTitle: data.jobTitle || '',
        phone: data.phone || '',
        department: data.department || '',
      });
    },
    [updateProfilePicture]
  );

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const res = await profileApi.getRecruiterProfile();
        const data = res?.data;
        if (active && data) {
          applyProfileData(data);
        }
      } catch (err) {
        if (active) {
          const parsed = extractApiError(err, 'Unable to load recruiter profile.');
          setError(typeof parsed === 'string' ? parsed : parsed.message);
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

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (!form.fullName.trim() || form.fullName.trim().length < 2) {
      setError('Full name must be at least 2 characters.');
      return;
    }

    setSaving(true);
    try {
      await profileApi.updateRecruiterProfile(form);
      await refreshUser();
      setSuccess('Your recruiter profile has been updated.');
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to update recruiter profile.');
      setError(typeof parsed === 'string' ? parsed : parsed.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-3xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Recruiter Profile</h1>
          <p className="mt-1 text-sm text-slate-600">
            Account email: <span className="font-medium text-slate-800">{email || '—'}</span>
          </p>

          {company && (
            <div className="mt-5 flex items-start gap-3 rounded-xl border border-slate-200 bg-slate-50 p-4">
              <div className="rounded-lg bg-indigo-50 p-2 text-indigo-600">
                <Building2 className="h-5 w-5" />
              </div>
              <div className="text-sm">
                <p className="font-semibold text-slate-900">{company.name}</p>
                <p className="text-slate-600">
                  {[company.industry, company.location].filter(Boolean).join(' • ') ||
                    'Assigned Organization'}
                </p>
              </div>
            </div>
          )}

          {loading ? (
            <div className="mt-8 flex items-center gap-2 text-sm text-slate-500">
              <Loader2 className="h-4 w-4 animate-spin text-indigo-600" />
              <span>Loading profile...</span>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="mt-6 space-y-5">
              {error && (
                <div className="flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              {success && (
                <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{success}</span>
                </div>
              )}

              <ProfileAvatarEditor
                fullName={form.fullName}
                profilePicture={profilePicture}
                onUpload={(file) => profileApi.uploadRecruiterProfilePicture(file)}
                onRemove={() => profileApi.deleteRecruiterProfilePicture()}
                onProfileUpdated={applyProfileData}
              />

              <div className="grid gap-5 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Full Name</label>
                  <input
                    type="text"
                    required
                    value={form.fullName}
                    onChange={(e) => setForm((prev) => ({ ...prev, fullName: e.target.value }))}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Job Title</label>
                  <input
                    type="text"
                    value={form.jobTitle}
                    onChange={(e) => setForm((prev) => ({ ...prev, jobTitle: e.target.value }))}
                    placeholder="Senior Technical Recruiter"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Department</label>
                  <input
                    type="text"
                    value={form.department}
                    onChange={(e) => setForm((prev) => ({ ...prev, department: e.target.value }))}
                    placeholder="Talent Acquisition"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Phone</label>
                  <input
                    type="text"
                    value={form.phone}
                    onChange={(e) => setForm((prev) => ({ ...prev, phone: e.target.value }))}
                    placeholder="+1 555 0199"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
              </div>

              <div className="flex justify-end pt-2">
                <button
                  type="submit"
                  disabled={saving}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700 disabled:opacity-60"
                >
                  {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
                  {saving ? 'Saving...' : 'Save Changes'}
                </button>
              </div>
            </form>
          )}
        </div>
      </main>

      <Footer />
    </div>
  );
}
