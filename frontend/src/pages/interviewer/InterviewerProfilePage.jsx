import { AlertCircle, CheckCircle2, Loader2, Save } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { profileApi } from '../../api/profileApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import ProfileAvatarEditor from '../../components/common/ProfileAvatarEditor';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';

export default function InterviewerProfilePage() {
  const { refreshUser, updateProfilePicture } = useAuth();
  const [form, setForm] = useState({
    fullName: '',
    phone: '',
    designation: '',
    department: '',
    specialization: '',
    yearsOfExperience: 0,
    bio: '',
  });
  const [email, setEmail] = useState('');
  const [profilePicture, setProfilePicture] = useState('');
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
      setForm({
        fullName: data.fullName || '',
        phone: data.phone || '',
        designation: data.designation || '',
        department: data.department || '',
        specialization: data.specialization || '',
        yearsOfExperience: data.yearsOfExperience ?? 0,
        bio: data.bio || '',
      });
    },
    [updateProfilePicture]
  );

  useEffect(() => {
    let active = true;
    async function load() {
      try {
        const res = await profileApi.getInterviewerProfile();
        if (active && res?.data) {
          applyProfileData(res.data);
        }
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load interviewer profile.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [applyProfileData]);

  const handleChange = (field) => (e) => {
    const value = field === 'yearsOfExperience' ? Number(e.target.value || 0) : e.target.value;
    setForm((prev) => ({ ...prev, [field]: value }));
  };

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
      const res = await profileApi.updateInterviewerProfile(form);
      applyProfileData(res?.data);
      await refreshUser();
      setSuccess('Your interviewer profile has been updated.');
    } catch (err) {
      setError(extractApiError(err, 'Unable to update interviewer profile.').message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-3xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Interviewer Profile</h1>
          <p className="mt-1 text-sm text-slate-600">
            Account email: <span className="font-medium text-slate-800">{email || '—'}</span>
          </p>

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
                onUpload={(file) => profileApi.uploadInterviewerProfilePicture(file)}
                onRemove={() => profileApi.deleteInterviewerProfilePicture()}
                onProfileUpdated={applyProfileData}
              />

              <div className="grid gap-5 sm:grid-cols-2">
                <div>
                  <label className="block text-sm font-medium text-slate-700">Full Name</label>
                  <input
                    type="text"
                    required
                    value={form.fullName}
                    onChange={handleChange('fullName')}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Phone</label>
                  <input
                    type="text"
                    value={form.phone}
                    onChange={handleChange('phone')}
                    placeholder="+1 555 0140"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Designation</label>
                  <input
                    type="text"
                    value={form.designation}
                    onChange={handleChange('designation')}
                    placeholder="Principal Software Architect"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">Department</label>
                  <input
                    type="text"
                    value={form.department}
                    onChange={handleChange('department')}
                    placeholder="Platform Engineering"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">
                    Skills / Specialization
                  </label>
                  <input
                    type="text"
                    value={form.specialization}
                    onChange={handleChange('specialization')}
                    placeholder="Distributed Systems, Java, React, System Design"
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-slate-700">
                    Experience (Years)
                  </label>
                  <input
                    type="number"
                    min={0}
                    max={70}
                    value={form.yearsOfExperience}
                    onChange={handleChange('yearsOfExperience')}
                    className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                  />
                </div>
              </div>

              <div>
                <label className="block text-sm font-medium text-slate-700">
                  Interviewer Bio / Focus Areas
                </label>
                <textarea
                  rows={3}
                  value={form.bio}
                  onChange={handleChange('bio')}
                  placeholder="Briefly describe your technical background and interview focus areas..."
                  className="mt-1.5 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-200"
                />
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
