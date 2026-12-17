export function extractApiError(error, fallback = 'Something went wrong. Please try again.') {
  const payload = error?.response?.data;
  if (!payload) {
    const isNetworkErr =
      !error?.response && (error?.message === 'Network Error' || error?.code === 'ERR_NETWORK');
    return {
      message: isNetworkErr
        ? 'Network Error: Cannot reach the backend server. Ensure Spring Boot is running on port 8080.'
        : error?.message || fallback,
      fieldErrors: {},
    };
  }

  if (typeof payload === 'string') {
    const trimmed = payload.trim();
    const isHtml = trimmed.startsWith('<');
    return {
      message: !isHtml && trimmed ? trimmed : error?.message || fallback,
      fieldErrors: {},
    };
  }

  if (payload.data && typeof payload.data === 'object' && !Array.isArray(payload.data)) {
    const fieldMessages = Object.values(payload.data).filter(Boolean);
    if (fieldMessages.length > 0) {
      const baseMsg = payload.message && payload.message !== 'Validation failed'
        ? payload.message
        : null;
      return {
        message: baseMsg || fieldMessages.join(' • ') || fallback,
        fieldErrors: payload.data,
      };
    }
  }

  return {
    message: payload.message || fallback,
    fieldErrors: {},
  };
}
