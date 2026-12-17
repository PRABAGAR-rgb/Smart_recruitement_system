import { AlertCircle, Camera, CheckCircle2, Loader2, Pencil, Trash2, User } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../../context/AuthContext';
import { extractApiError } from '../../utils/apiError';
import ProfilePhotoCropModal from './ProfilePhotoCropModal';

const ALLOWED_IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp'];
const MAX_PICKED_IMAGE_BYTES = 5 * 1024 * 1024;

function getInitials(name) {
  const parts = (name || '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export default function ProfileAvatarEditor({
  fullName,
  profilePicture,
  onUpload,
  onRemove,
  onProfileUpdated,
}) {
  const { updateProfilePicture } = useAuth();
  const [removing, setRemoving] = useState(false);
  const [message, setMessage] = useState({ error: '', success: '' });
  const [pendingPhoto, setPendingPhoto] = useState(null);
  const inputRef = useRef(null);

  const clearPendingPhoto = useCallback(() => {
    setPendingPhoto((prev) => {
      if (prev?.objectUrl) {
        URL.revokeObjectURL(prev.objectUrl);
      }
      return null;
    });
  }, []);

  useEffect(() => {
    return () => {
      setPendingPhoto((prev) => {
        if (prev?.objectUrl) {
          URL.revokeObjectURL(prev.objectUrl);
        }
        return null;
      });
    };
  }, []);

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setMessage({ error: '', success: '' });

    if (!ALLOWED_IMAGE_TYPES.includes(file.type)) {
      setMessage({
        error: 'Only PNG, JPEG, or WebP images are supported.',
        success: '',
      });
      e.target.value = '';
      return;
    }

    if (file.size > MAX_PICKED_IMAGE_BYTES) {
      setMessage({
        error: 'Selected image must not exceed 5 MB.',
        success: '',
      });
      e.target.value = '';
      return;
    }

    const objectUrl = URL.createObjectURL(file);
    setPendingPhoto((prev) => {
      if (prev?.objectUrl) {
        URL.revokeObjectURL(prev.objectUrl);
      }
      return {
        objectUrl,
        fileName: file.name,
        fileType: file.type,
      };
    });
    e.target.value = '';
  };

  const handleSaveCroppedPhoto = async (croppedFile) => {
    try {
      const res = await onUpload(croppedFile);
      const updatedProfile = res?.data;
      onProfileUpdated?.(updatedProfile);
      updateProfilePicture(updatedProfile?.profilePicture || '');
      clearPendingPhoto();
      setMessage({ error: '', success: 'Profile photo updated.' });
    } catch (err) {
      const errorText = extractApiError(err, 'Unable to upload profile photo.').message;
      setMessage({ error: errorText, success: '' });
      throw new Error(errorText);
    }
  };

  const handleRemove = async () => {
    setMessage({ error: '', success: '' });
    setRemoving(true);
    try {
      const res = await onRemove();
      const updatedProfile = res?.data;
      onProfileUpdated?.(updatedProfile);
      updateProfilePicture(updatedProfile?.profilePicture || '');
      setMessage({ error: '', success: 'Profile photo removed.' });
    } catch (err) {
      setMessage({
        error: extractApiError(err, 'Unable to remove profile photo.').message,
        success: '',
      });
    } finally {
      setRemoving(false);
    }
  };

  const initials = getInitials(fullName);

  return (
    <div className="flex flex-col items-center border-b border-slate-100 pb-6 text-center">
      <input
        ref={inputRef}
        type="file"
        accept="image/png,image/jpeg,image/webp"
        onChange={handleFileChange}
        className="hidden"
      />

      <div className="relative">
        <button
          type="button"
          disabled={removing}
          onClick={() => inputRef.current?.click()}
          title={profilePicture ? 'Edit profile photo' : 'Upload profile photo'}
          className="group relative flex h-28 w-28 items-center justify-center overflow-hidden rounded-full border-2 border-indigo-100 bg-gradient-to-br from-indigo-50 to-slate-100 text-2xl font-bold text-indigo-700 shadow-sm transition hover:border-indigo-300 focus:outline-none focus:ring-4 focus:ring-indigo-100 disabled:opacity-60"
        >
          {profilePicture ? (
            <img
              src={profilePicture}
              alt={fullName || 'Profile picture'}
              className="h-full w-full object-cover"
            />
          ) : initials ? (
            <span>{initials}</span>
          ) : (
            <User className="h-10 w-10 text-indigo-400" />
          )}

          <span className="absolute inset-0 flex items-center justify-center bg-slate-900/40 text-white opacity-0 transition group-hover:opacity-100">
            {removing ? <Loader2 className="h-5 w-5 animate-spin" /> : <Camera className="h-5 w-5" />}
          </span>
        </button>

        <button
          type="button"
          disabled={removing}
          onClick={() => inputRef.current?.click()}
          aria-label="Edit profile photo"
          className="absolute bottom-0 right-0 flex h-8 w-8 items-center justify-center rounded-full border-2 border-white bg-indigo-600 text-white shadow-sm transition hover:bg-indigo-700 disabled:opacity-60"
        >
          {removing ? (
            <Loader2 className="h-3.5 w-3.5 animate-spin" />
          ) : (
            <Pencil className="h-3.5 w-3.5" />
          )}
        </button>
      </div>

      <div className="mt-3 flex flex-wrap items-center justify-center gap-2">
        <button
          type="button"
          disabled={removing}
          onClick={() => inputRef.current?.click()}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-50 disabled:opacity-60"
        >
          <Camera className="h-3.5 w-3.5 text-indigo-600" />
          Upload Profile Photo
        </button>

        {profilePicture && (
          <button
            type="button"
            disabled={removing}
            onClick={handleRemove}
            className="inline-flex items-center gap-1.5 rounded-lg border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 transition hover:bg-rose-100 disabled:opacity-60"
          >
            {removing ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Trash2 className="h-3.5 w-3.5" />}
            Remove
          </button>
        )}
      </div>

      <p className="mt-1.5 text-xs text-slate-500">PNG, JPG, or WebP (cropped output up to 2 MB)</p>

      {message.error && (
        <div className="mt-2.5 inline-flex items-center gap-1.5 rounded-lg border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-medium text-rose-700">
          <AlertCircle className="h-3.5 w-3.5 shrink-0" />
          <span>{message.error}</span>
        </div>
      )}
      {message.success && (
        <div className="mt-2.5 inline-flex items-center gap-1.5 rounded-lg border border-emerald-200 bg-emerald-50 px-3 py-1.5 text-xs font-medium text-emerald-700">
          <CheckCircle2 className="h-3.5 w-3.5 shrink-0" />
          <span>{message.success}</span>
        </div>
      )}

      <ProfilePhotoCropModal
        isOpen={Boolean(pendingPhoto)}
        imageSrc={pendingPhoto?.objectUrl || ''}
        fileName={pendingPhoto?.fileName || 'profile-photo'}
        fileType={pendingPhoto?.fileType || 'image/png'}
        onCancel={clearPendingPhoto}
        onSave={handleSaveCroppedPhoto}
      />
    </div>
  );
}
