const MAX_OUTPUT_DIMENSION = 512;
const MAX_UPLOAD_BYTES = 2 * 1024 * 1024;

function loadImage(src) {
  return new Promise((resolve, reject) => {
    const image = new Image();
    image.addEventListener('load', () => resolve(image));
    image.addEventListener('error', () => reject(new Error('Unable to load selected image.')));
    image.src = src;
  });
}

function getRadianAngle(degreeValue) {
  return (degreeValue * Math.PI) / 180;
}

function rotateSize(width, height, rotation) {
  const rotRad = getRadianAngle(rotation);
  return {
    width: Math.abs(Math.cos(rotRad) * width) + Math.abs(Math.sin(rotRad) * height),
    height: Math.abs(Math.sin(rotRad) * width) + Math.abs(Math.cos(rotRad) * height),
  };
}

function canvasToBlob(canvas, type, quality) {
  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('Failed to generate cropped image.'));
          return;
        }
        resolve(blob);
      },
      type,
      quality
    );
  });
}

/**
 * Generates a cropped, rotated File from an image source and pixel crop coordinates.
 */
export async function getCroppedImageFile(
  imageSrc,
  pixelCrop,
  rotation = 0,
  preferredType = 'image/png',
  baseFileName = 'profile-photo'
) {
  const image = await loadImage(imageSrc);
  const rotRad = getRadianAngle(rotation);
  const { width: bBoxWidth, height: bBoxHeight } = rotateSize(image.width, image.height, rotation);

  const rotationCanvas = document.createElement('canvas');
  rotationCanvas.width = Math.max(1, Math.round(bBoxWidth));
  rotationCanvas.height = Math.max(1, Math.round(bBoxHeight));
  const rotCtx = rotationCanvas.getContext('2d');
  if (!rotCtx) {
    throw new Error('Canvas 2D context is unavailable.');
  }

  rotCtx.translate(rotationCanvas.width / 2, rotationCanvas.height / 2);
  rotCtx.rotate(rotRad);
  rotCtx.translate(-image.width / 2, -image.height / 2);
  rotCtx.drawImage(image, 0, 0);

  const cropWidth = Math.max(1, Math.round(pixelCrop.width));
  const cropHeight = Math.max(1, Math.round(pixelCrop.height));
  const targetSize = Math.min(MAX_OUTPUT_DIMENSION, Math.max(cropWidth, cropHeight));
  const scale = targetSize / Math.max(cropWidth, cropHeight);

  const outputCanvas = document.createElement('canvas');
  outputCanvas.width = Math.max(1, Math.round(cropWidth * scale));
  outputCanvas.height = Math.max(1, Math.round(cropHeight * scale));
  const outCtx = outputCanvas.getContext('2d');
  if (!outCtx) {
    throw new Error('Canvas 2D context is unavailable.');
  }

  outCtx.imageSmoothingEnabled = true;
  outCtx.imageSmoothingQuality = 'high';
  outCtx.drawImage(
    rotationCanvas,
    Math.round(pixelCrop.x),
    Math.round(pixelCrop.y),
    cropWidth,
    cropHeight,
    0,
    0,
    outputCanvas.width,
    outputCanvas.height
  );

  const normalizedType =
    preferredType === 'image/jpeg' || preferredType === 'image/webp' ? preferredType : 'image/png';
  let blob = await canvasToBlob(outputCanvas, normalizedType, 0.92);
  let finalType = normalizedType;

  if (blob.size > MAX_UPLOAD_BYTES && normalizedType !== 'image/jpeg') {
    blob = await canvasToBlob(outputCanvas, 'image/jpeg', 0.9);
    finalType = 'image/jpeg';
  }

  if (blob.size > MAX_UPLOAD_BYTES) {
    throw new Error('Cropped image still exceeds 2 MB. Please choose a smaller image.');
  }

  const ext = finalType === 'image/jpeg' ? 'jpg' : finalType === 'image/webp' ? 'webp' : 'png';
  const cleanBase = baseFileName.replace(/\.[^/.]+$/, '') || 'profile-photo';
  return new File([blob], `${cleanBase}.${ext}`, { type: finalType });
}

/**
 * Renders a lightweight data URL thumbnail for live circular preview display.
 */
export async function renderCircularPreviewDataUrl(imageSrc, pixelCrop, rotation = 0) {
  if (!imageSrc || !pixelCrop || pixelCrop.width <= 0 || pixelCrop.height <= 0) {
    return '';
  }
  const image = await loadImage(imageSrc);
  const rotRad = getRadianAngle(rotation);
  const { width: bBoxWidth, height: bBoxHeight } = rotateSize(image.width, image.height, rotation);

  const rotationCanvas = document.createElement('canvas');
  rotationCanvas.width = Math.max(1, Math.round(bBoxWidth));
  rotationCanvas.height = Math.max(1, Math.round(bBoxHeight));
  const rotCtx = rotationCanvas.getContext('2d');
  if (!rotCtx) return '';

  rotCtx.translate(rotationCanvas.width / 2, rotationCanvas.height / 2);
  rotCtx.rotate(rotRad);
  rotCtx.translate(-image.width / 2, -image.height / 2);
  rotCtx.drawImage(image, 0, 0);

  const previewCanvas = document.createElement('canvas');
  previewCanvas.width = 160;
  previewCanvas.height = 160;
  const pCtx = previewCanvas.getContext('2d');
  if (!pCtx) return '';

  pCtx.imageSmoothingEnabled = true;
  pCtx.imageSmoothingQuality = 'high';
  pCtx.drawImage(
    rotationCanvas,
    Math.round(pixelCrop.x),
    Math.round(pixelCrop.y),
    Math.max(1, Math.round(pixelCrop.width)),
    Math.max(1, Math.round(pixelCrop.height)),
    0,
    0,
    160,
    160
  );

  return previewCanvas.toDataURL('image/png');
}
