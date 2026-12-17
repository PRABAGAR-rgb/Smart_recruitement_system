import {
  AlertCircle,
  Loader2,
  Move,
  RotateCcw,
  RotateCw,
  Save,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import Cropper from 'react-easy-crop';
import { getCroppedImageFile, renderCircularPreviewDataUrl } from '../../utils/cropImage';

export default function ProfilePhotoCropModal({
  isOpen,
  imageSrc,
  fileName,
  fileType,
  onCancel,
  onSave,
}) {
  const [crop, setCrop] = useState({ x: 0, y: 0 });
  const [zoom, setZoom] = useState(1);
  const [rotation, setRotation] = useState(0);
  const [croppedAreaPixels, setCroppedAreaPixels] = useState(null);
  const [livePreviewUrl, setLivePreviewUrl] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (isOpen) {
      setCrop({ x: 0, y: 0 });
      setZoom(1);
      setRotation(0);
      setCroppedAreaPixels(null);
      setLivePreviewUrl('');
      setError('');
      setSaving(false);
    }
  }, [isOpen, imageSrc]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (e) => {
      if (e.key === 'Escape' && !saving) {
        onCancel();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, saving, onCancel]);

  useEffect(() => {
    if (!isOpen || !imageSrc || !croppedAreaPixels) return;
    let active = true;
    const timer = setTimeout(() => {
      renderCircularPreviewDataUrl(imageSrc, croppedAreaPixels, rotation)
        .then((url) => {
          if (active && url) setLivePreviewUrl(url);
        })
        .catch(() => {});
    }, 60);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [isOpen, imageSrc, croppedAreaPixels, rotation]);

  const onCropComplete = useCallback((_, areaPixels) => {
    setCroppedAreaPixels(areaPixels);
  }, []);

  const handleReset = () => {
    setCrop({ x: 0, y: 0 });
    setZoom(1);
    setRotation(0);
    setError('');
  };

  const handleRotateLeft = () => {
    setRotation((prev) => (prev - 90 + 360) % 360);
  };

  const handleRotateRight = () => {
    setRotation((prev) => (prev + 90) % 360);
  };

  const handleSave = async () => {
    if (!imageSrc || !croppedAreaPixels) {
      setError('Please wait for the image preview to finish loading.');
      return;
    }
    setError('');
    setSaving(true);
    try {
      const croppedFile = await getCroppedImageFile(
        imageSrc,
        croppedAreaPixels,
        rotation,
        fileType,
        fileName
      );
      await onSave(croppedFile);
    } catch (err) {
      setError(err?.message || 'Unable to save profile photo. Please try again.');
    } finally {
      setSaving(false);
    }
  };

  if (!isOpen || !imageSrc) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/70 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="crop-modal-title"
    >
      <div className="flex max-h-[92vh] w-full max-w-2xl flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-slate-200 px-6 py-4">
          <div>
            <h2 id="crop-modal-title" className="text-lg font-bold text-slate-900">
              Adjust Profile Photo
            </h2>
            <p className="text-xs text-slate-500">
              Drag to reposition, zoom, or rotate for your circular ATS profile avatar.
            </p>
          </div>
          <button
            type="button"
            disabled={saving}
            onClick={onCancel}
            aria-label="Close modal"
            className="rounded-lg p-1.5 text-slate-400 transition hover:bg-slate-100 hover:text-slate-700 disabled:opacity-50"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Body */}
        <div className="overflow-y-auto px-6 py-5">
          {error && (
            <div className="mb-4 flex items-start gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          <div className="grid gap-6 md:grid-cols-[1fr_176px]">
            {/* Crop Workspace */}
            <div className="flex flex-col">
              <div className="relative h-72 w-full overflow-hidden rounded-xl bg-slate-950 sm:h-80">
                <Cropper
                  image={imageSrc}
                  crop={crop}
                  zoom={zoom}
                  rotation={rotation}
                  aspect={1}
                  cropShape="round"
                  showGrid={false}
                  onCropChange={setCrop}
                  onZoomChange={setZoom}
                  onRotationChange={setRotation}
                  onCropComplete={onCropComplete}
                />
              </div>
              <p className="mt-2 inline-flex items-center justify-center gap-1.5 text-xs text-slate-500">
                <Move className="h-3.5 w-3.5 text-indigo-600" />
                Drag image inside the circle to adjust framing
              </p>
            </div>

            {/* Live Circular Preview */}
            <div className="flex flex-col items-center justify-center rounded-xl border border-slate-200 bg-slate-50 p-4 text-center">
              <span className="text-xs font-semibold uppercase tracking-wide text-slate-500">
                Live Preview
              </span>
              <div className="mt-3 flex h-28 w-28 items-center justify-center overflow-hidden rounded-full border-2 border-indigo-200 bg-white shadow-sm">
                {livePreviewUrl ? (
                  <img
                    src={livePreviewUrl}
                    alt="Circular profile preview"
                    className="h-full w-full object-cover"
                  />
                ) : (
                  <Loader2 className="h-5 w-5 animate-spin text-indigo-500" />
                )}
              </div>
              <p className="mt-3 text-[11px] leading-relaxed text-slate-500">
                Shown on your Profile, Dashboard, and Header.
              </p>
            </div>
          </div>

          {/* Controls */}
          <div className="mt-5 space-y-4 rounded-xl border border-slate-200 bg-slate-50/70 p-4">
            <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:gap-4">
              <span className="w-20 shrink-0 text-xs font-semibold text-slate-700">
                Zoom ({Math.round(zoom * 100)}%)
              </span>
              <div className="flex flex-1 items-center gap-2.5">
                <button
                  type="button"
                  disabled={saving || zoom <= 1}
                  onClick={() => setZoom((z) => Math.max(1, Number((z - 0.1).toFixed(2))))}
                  aria-label="Zoom out"
                  className="rounded-lg border border-slate-300 bg-white p-1.5 text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
                >
                  <ZoomOut className="h-4 w-4" />
                </button>
                <input
                  type="range"
                  min={1}
                  max={3}
                  step={0.05}
                  value={zoom}
                  disabled={saving}
                  onChange={(e) => setZoom(Number(e.target.value))}
                  aria-label="Zoom slider"
                  className="h-2 w-full cursor-pointer accent-indigo-600"
                />
                <button
                  type="button"
                  disabled={saving || zoom >= 3}
                  onClick={() => setZoom((z) => Math.min(3, Number((z + 0.1).toFixed(2))))}
                  aria-label="Zoom in"
                  className="rounded-lg border border-slate-300 bg-white p-1.5 text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
                >
                  <ZoomIn className="h-4 w-4" />
                </button>
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-200/80 pt-3">
              <div className="flex items-center gap-2">
                <span className="w-20 text-xs font-semibold text-slate-700">
                  Rotate ({rotation}&deg;)
                </span>
                <button
                  type="button"
                  disabled={saving}
                  onClick={handleRotateLeft}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  Left 90&deg;
                </button>
                <button
                  type="button"
                  disabled={saving}
                  onClick={handleRotateRight}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
                >
                  <RotateCw className="h-3.5 w-3.5" />
                  Right 90&deg;
                </button>
              </div>

              <button
                type="button"
                disabled={saving}
                onClick={handleReset}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
              >
                <RotateCcw className="h-3.5 w-3.5" />
                Reset
              </button>
            </div>
          </div>
        </div>

        {/* Footer */}
        <div className="flex flex-wrap items-center justify-end gap-2.5 border-t border-slate-200 bg-slate-50 px-6 py-4">
          <button
            type="button"
            disabled={saving}
            onClick={onCancel}
            className="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 disabled:opacity-50"
          >
            Cancel
          </button>
          <button
            type="button"
            disabled={saving}
            onClick={handleSave}
            className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-5 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-indigo-700 disabled:opacity-60"
          >
            {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
            {saving ? 'Saving...' : 'Save Photo'}
          </button>
        </div>
      </div>
    </div>
  );
}
