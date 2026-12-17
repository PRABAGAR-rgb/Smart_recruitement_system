import { AlertCircle, Download, Loader2, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { recruitmentApi } from '../../api/recruitmentApi';
import { extractApiError } from '../../utils/apiError';

export default function ResumePreviewModal({ resumeId, fileName, onClose }) {
  const [blobUrl, setBlobUrl] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!resumeId) return undefined;
    let active = true;
    let createdUrl = '';

    async function loadPreview() {
      setLoading(true);
      setError('');
      try {
        const url = await recruitmentApi.previewResumeBlobUrl(resumeId);
        createdUrl = url;
        if (active) {
          setBlobUrl(url);
        } else {
          window.URL.revokeObjectURL(url);
        }
      } catch (err) {
        if (active) {
          setError(extractApiError(err, 'Unable to load PDF preview.').message);
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    loadPreview();

    return () => {
      active = false;
      if (createdUrl) {
        window.URL.revokeObjectURL(createdUrl);
      }
    };
  }, [resumeId]);

  if (!resumeId) return null;

  const handleDownload = async () => {
    try {
      await recruitmentApi.downloadResume(resumeId, fileName || 'resume.pdf');
    } catch (err) {
      setError(extractApiError(err, 'Unable to download resume.').message);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/70 p-4 backdrop-blur-sm">
      <div className="flex h-[85vh] w-full max-w-4xl flex-col overflow-hidden rounded-2xl bg-white shadow-2xl">
        <div className="flex items-center justify-between border-b border-slate-200 px-5 py-3.5">
          <div className="min-w-0">
            <h2 className="truncate text-base font-semibold text-slate-900">
              {fileName || 'Resume Preview'}
            </h2>
            <p className="text-xs text-slate-500">Private PDF preview</p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={handleDownload}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Download className="h-3.5 w-3.5" />
              Download
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close resume preview"
              className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-700"
            >
              <X className="h-5 w-5" />
            </button>
          </div>
        </div>

        <div className="flex-1 bg-slate-100">
          {loading ? (
            <div className="flex h-full items-center justify-center text-sm text-slate-500">
              <Loader2 className="mr-2 h-5 w-5 animate-spin text-indigo-600" />
              Loading PDF preview...
            </div>
          ) : error ? (
            <div className="flex h-full items-center justify-center p-6">
              <div className="flex items-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="h-5 w-5 shrink-0" />
                <span>{error}</span>
              </div>
            </div>
          ) : (
            <iframe
              src={blobUrl}
              title={fileName || 'Resume PDF Preview'}
              className="h-full w-full border-0"
            />
          )}
        </div>
      </div>
    </div>
  );
}
