export function getMyFeedbackForInterview(interview, userId) {
  if (!interview?.feedbacks || !userId) return null;
  return interview.feedbacks.find((fb) => fb.interviewerUserId === userId) || null;
}

export function getEvaluationBadgeInfo(interview, userId) {
  const myFb = getMyFeedbackForInterview(interview, userId);
  if (!myFb) {
    return {
      label: 'Pending Feedback',
      status: 'PENDING',
      classes: 'border-amber-200 bg-amber-50 text-amber-800',
    };
  }
  if (myFb.status === 'DRAFT') {
    return {
      label: 'Draft Saved',
      status: 'DRAFT',
      classes: 'border-sky-200 bg-sky-50 text-sky-700',
    };
  }
  return {
    label: 'Submitted',
    status: 'SUBMITTED',
    classes: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  };
}
