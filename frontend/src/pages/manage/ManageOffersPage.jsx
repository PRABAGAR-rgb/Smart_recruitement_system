import {
  AlertCircle,
  Award,
  CheckCircle2,
  Clock,
  Edit3,
  Loader2,
  Lock,
  Search,
  Send,
  TimerOff,
  X,
  XCircle,
} from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { recruitmentApi } from '../../api/recruitmentApi';
import Footer from '../../components/common/Footer';
import Navbar from '../../components/common/Navbar';
import { extractApiError } from '../../utils/apiError';
import {
  formatCompensation,
  formatDate,
  formatDateTime,
  formatEnumLabel,
  getOfferStatusBadge,
} from '../../utils/formatters';

export default function ManageOffersPage() {
  const [offers, setOffers] = useState([]);
  const [statusFilter, setStatusFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [editTarget, setEditTarget] = useState(null);
  const [editForm, setEditForm] = useState({
    jobTitle: '',
    compensationAmount: '',
    compensationCurrency: 'USD',
    compensationFrequency: 'ANNUAL',
    employmentType: 'FULL_TIME',
    workMode: 'ONSITE',
    startDate: '',
    expirationDate: '',
    terms: '',
    internalNotes: '',
  });
  const [savingEdit, setSavingEdit] = useState(false);

  const loadOffers = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const res = await recruitmentApi.listManagedOffers();
      setOffers(res?.data || []);
    } catch (err) {
      setError(extractApiError(err, 'Unable to load offers.').message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadOffers();
  }, [loadOffers]);

  const openEditModal = (offer) => {
    setEditTarget(offer);
    setEditForm({
      jobTitle: offer.jobTitle || '',
      compensationAmount: offer.compensationAmount ?? '',
      compensationCurrency: offer.compensationCurrency || 'USD',
      compensationFrequency: offer.compensationFrequency || 'ANNUAL',
      employmentType: offer.employmentType || 'FULL_TIME',
      workMode: offer.workMode || 'ONSITE',
      startDate: offer.startDate || '',
      expirationDate: offer.expirationDate || '',
      terms: offer.terms || '',
      internalNotes: offer.internalNotes || '',
    });
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    if (!editTarget) return;
    setError('');
    setNotice('');
    setSavingEdit(true);
    try {
      await recruitmentApi.updateDraftOffer(editTarget.id, {
        ...editForm,
        compensationAmount: Number(editForm.compensationAmount),
      });
      setEditTarget(null);
      setNotice('Draft offer updated.');
      await loadOffers();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update draft offer.').message);
    } finally {
      setSavingEdit(false);
    }
  };

  const handleLifecycleAction = async (offerId, actionFn, successMessage, promptLabel = null) => {
    let note = '';
    if (promptLabel) {
      const entered = window.prompt(promptLabel, '');
      if (entered === null) return;
      note = entered;
    }
    setError('');
    setNotice('');
    setBusyId(offerId);
    try {
      await actionFn(offerId, note);
      setNotice(successMessage);
      await loadOffers();
    } catch (err) {
      setError(extractApiError(err, 'Unable to update offer status.').message);
    } finally {
      setBusyId(null);
    }
  };

  const filtered = offers.filter((offer) => {
    const matchesStatus = !statusFilter || offer.status === statusFilter;
    const q = search.trim().toLowerCase();
    const matchesText =
      !q ||
      offer.candidateName?.toLowerCase().includes(q) ||
      offer.jobTitle?.toLowerCase().includes(q) ||
      offer.companyName?.toLowerCase().includes(q);
    return matchesStatus && matchesText;
  });

  return (
    <div className="flex min-h-screen flex-col bg-slate-50">
      <Navbar />

      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-10 sm:px-6 lg:px-8">
        <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900">
              Offer Management &amp; Tracking
            </h1>
            <p className="mt-1 text-sm text-slate-600">
              Review draft, sent, accepted, declined, expired, and withdrawn offers across your
              openings. Create new offers directly from a candidate&apos;s application page.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Link
              to="/manage/jobs"
              className="rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700"
            >
              Open Jobs &amp; Applicants
            </Link>
            <Link
              to="/manage/onboarding"
              className="rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              Onboarding Handoffs
            </Link>
          </div>
        </div>

        {(error || notice) && (
          <div className="mt-5">
            {error && (
              <div className="flex items-start gap-2.5 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{error}</span>
              </div>
            )}
            {notice && (
              <div className="flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-700">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{notice}</span>
              </div>
            )}
          </div>
        )}

        <div className="mt-6 flex flex-col gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3.5 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search by candidate, offered title, or company..."
              className="w-full rounded-xl border border-slate-200 py-2 pl-10 pr-3 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm sm:w-52"
          >
            <option value="">All Offer Statuses</option>
            {['DRAFT', 'SENT', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'WITHDRAWN'].map((st) => (
              <option key={st} value={st}>
                {formatEnumLabel(st)}
              </option>
            ))}
          </select>
        </div>

        {loading ? (
          <div className="mt-10 flex items-center justify-center gap-2 text-slate-600">
            <Loader2 className="h-5 w-5 animate-spin text-indigo-600" />
            <span>Loading offers...</span>
          </div>
        ) : filtered.length === 0 ? (
          <div className="mt-8 rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center">
            <Award className="mx-auto h-10 w-10 text-slate-300" />
            <h2 className="mt-3 text-base font-semibold text-slate-900">No offers found</h2>
            <p className="mt-1 text-sm text-slate-500">
              Select a candidate in Screening, Interview, or Offer stage under Manage Jobs to
              draft and send an offer.
            </p>
          </div>
        ) : (
          <div className="mt-6 space-y-5">
            {filtered.map((offer) => (
              <div
                key={offer.id}
                className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm"
              >
                <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                  <div>
                    <div className="flex flex-wrap items-center gap-2.5">
                      <h2 className="text-lg font-semibold text-slate-900">{offer.jobTitle}</h2>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold ${getOfferStatusBadge(
                          offer.status,
                        )}`}
                      >
                        {formatEnumLabel(offer.status)}
                      </span>
                      <span className="rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-600">
                        {formatEnumLabel(offer.employmentType)} • {formatEnumLabel(offer.workMode)}
                      </span>
                    </div>

                    <p className="mt-1 text-sm text-slate-600">
                      Candidate: <strong>{offer.candidateName}</strong> ({offer.candidateEmail}) •{' '}
                      <Link
                        to={`/manage/jobs/${offer.jobId}/applications`}
                        className="font-medium text-indigo-600 hover:underline"
                      >
                        View in Pipeline
                      </Link>
                    </p>

                    <div className="mt-3 flex flex-wrap gap-4 text-xs text-slate-600">
                      <span>
                        <strong>Compensation:</strong>{' '}
                        {formatCompensation(
                          offer.compensationAmount,
                          offer.compensationCurrency,
                          offer.compensationFrequency,
                        )}
                      </span>
                      <span>
                        <strong>Start Date:</strong> {formatDate(offer.startDate)}
                      </span>
                      <span>
                        <strong>Expires:</strong> {formatDate(offer.expirationDate)}
                      </span>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    {offer.status === 'DRAFT' && (
                      <>
                        <button
                          type="button"
                          onClick={() => openEditModal(offer)}
                          disabled={busyId === offer.id}
                          className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                          Edit Draft
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            handleLifecycleAction(
                              offer.id,
                              recruitmentApi.sendOffer,
                              'Offer sent to candidate.',
                            )
                          }
                          disabled={busyId === offer.id}
                          className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                        >
                          <Send className="h-3.5 w-3.5" />
                          Send Offer
                        </button>
                      </>
                    )}

                    {(offer.status === 'DRAFT' || offer.status === 'SENT') && (
                      <button
                        type="button"
                        onClick={() =>
                          handleLifecycleAction(
                            offer.id,
                            recruitmentApi.withdrawOffer,
                            'Offer withdrawn.',
                            'Optional withdrawal reason:',
                          )
                        }
                        disabled={busyId === offer.id}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700 hover:bg-rose-100"
                      >
                        <XCircle className="h-3.5 w-3.5" />
                        Withdraw
                      </button>
                    )}

                    {offer.status === 'SENT' && (
                      <button
                        type="button"
                        onClick={() =>
                          handleLifecycleAction(
                            offer.id,
                            recruitmentApi.expireOffer,
                            'Offer marked as expired.',
                            'Optional expiration note:',
                          )
                        }
                        disabled={busyId === offer.id}
                        className="inline-flex items-center gap-1.5 rounded-xl border border-amber-200 bg-amber-50 px-3 py-1.5 text-xs font-semibold text-amber-800 hover:bg-amber-100"
                      >
                        <TimerOff className="h-3.5 w-3.5" />
                        Mark Expired
                      </button>
                    )}

                    {offer.status === 'ACCEPTED' && (
                      <Link
                        to="/manage/onboarding"
                        className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700"
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        View Onboarding Handoff
                      </Link>
                    )}
                  </div>
                </div>

                {offer.terms && (
                  <div className="mt-4 rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs text-slate-700">
                    <strong>Terms &amp; Benefits:</strong> {offer.terms}
                  </div>
                )}

                {offer.candidateResponseNote && (
                  <div className="mt-3 rounded-xl border border-indigo-100 bg-indigo-50/50 p-3 text-xs text-slate-700">
                    <strong>Candidate Response Note:</strong> {offer.candidateResponseNote}
                  </div>
                )}

                {offer.internalNotes && (
                  <div className="mt-3 flex items-start gap-2 rounded-xl border border-amber-100 bg-amber-50/60 p-3 text-xs text-amber-900">
                    <Lock className="mt-0.5 h-3.5 w-3.5 shrink-0" />
                    <span>
                      <strong>Private Staff Notes:</strong> {offer.internalNotes}
                    </span>
                  </div>
                )}

                {offer.history?.length > 0 && (
                  <div className="mt-4 border-t border-slate-100 pt-3">
                    <p className="text-xs font-semibold text-slate-700">Offer Audit History</p>
                    <ul className="mt-2 space-y-1.5">
                      {offer.history.map((item) => (
                        <li
                          key={item.id}
                          className="flex flex-wrap items-center gap-2 text-xs text-slate-600"
                        >
                          <Clock className="h-3.5 w-3.5 text-indigo-500" />
                          <span className="font-semibold text-slate-800">
                            {item.fromStatus
                              ? `${item.fromStatus} → ${item.toStatus}`
                              : item.toStatus}
                          </span>
                          <span>by {item.changedByName}</span>
                          <span className="text-slate-400">• {formatDateTime(item.changedAt)}</span>
                          {item.note && <span className="text-slate-500">({item.note})</span>}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </main>

      <Footer />

      {editTarget && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl bg-white p-6 shadow-xl">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <div>
                <h2 className="text-lg font-bold text-slate-900">Edit Draft Offer</h2>
                <p className="text-xs text-slate-500">Candidate: {editTarget.candidateName}</p>
              </div>
              <button
                type="button"
                onClick={() => setEditTarget(null)}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <form onSubmit={handleSaveEdit} className="mt-4 space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Offered Job Title
                  </label>
                  <input
                    type="text"
                    required
                    value={editForm.jobTitle}
                    onChange={(e) => setEditForm((p) => ({ ...p, jobTitle: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Compensation Amount
                  </label>
                  <input
                    type="number"
                    required
                    min="0.01"
                    step="0.01"
                    value={editForm.compensationAmount}
                    onChange={(e) =>
                      setEditForm((p) => ({ ...p, compensationAmount: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <div>
                    <label className="block text-xs font-medium text-slate-700">Currency</label>
                    <input
                      type="text"
                      required
                      maxLength={3}
                      value={editForm.compensationCurrency}
                      onChange={(e) =>
                        setEditForm((p) => ({
                          ...p,
                          compensationCurrency: e.target.value.toUpperCase(),
                        }))
                      }
                      className="mt-1 w-full rounded-xl border border-slate-300 px-3 py-2 text-sm uppercase"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-slate-700">Frequency</label>
                    <select
                      value={editForm.compensationFrequency}
                      onChange={(e) =>
                        setEditForm((p) => ({ ...p, compensationFrequency: e.target.value }))
                      }
                      className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-2.5 py-2 text-sm"
                    >
                      <option value="ANNUAL">Annual</option>
                      <option value="MONTHLY">Monthly</option>
                      <option value="HOURLY">Hourly</option>
                    </select>
                  </div>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Employment Type
                  </label>
                  <select
                    value={editForm.employmentType}
                    onChange={(e) =>
                      setEditForm((p) => ({ ...p, employmentType: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="FULL_TIME">Full Time</option>
                    <option value="PART_TIME">Part Time</option>
                    <option value="CONTRACT">Contract</option>
                    <option value="INTERNSHIP">Internship</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Work Mode</label>
                  <select
                    value={editForm.workMode}
                    onChange={(e) => setEditForm((p) => ({ ...p, workMode: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm"
                  >
                    <option value="ONSITE">Onsite</option>
                    <option value="HYBRID">Hybrid</option>
                    <option value="REMOTE">Remote</option>
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">Start Date</label>
                  <input
                    type="date"
                    required
                    value={editForm.startDate}
                    onChange={(e) => setEditForm((p) => ({ ...p, startDate: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700">
                    Offer Expiration Date
                  </label>
                  <input
                    type="date"
                    required
                    value={editForm.expirationDate}
                    onChange={(e) =>
                      setEditForm((p) => ({ ...p, expirationDate: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Terms &amp; Benefits (visible to candidate)
                  </label>
                  <textarea
                    rows={3}
                    value={editForm.terms}
                    onChange={(e) => setEditForm((p) => ({ ...p, terms: e.target.value }))}
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
                <div className="sm:col-span-2">
                  <label className="block text-xs font-medium text-slate-700">
                    Private Internal Notes (hidden from candidate)
                  </label>
                  <textarea
                    rows={2}
                    value={editForm.internalNotes}
                    onChange={(e) =>
                      setEditForm((p) => ({ ...p, internalNotes: e.target.value }))
                    }
                    className="mt-1 w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                  />
                </div>
              </div>
              <div className="flex justify-end gap-2 border-t border-slate-100 pt-4">
                <button
                  type="button"
                  onClick={() => setEditTarget(null)}
                  className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={savingEdit}
                  className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60"
                >
                  {savingEdit && <Loader2 className="h-4 w-4 animate-spin" />}
                  Save Draft
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
