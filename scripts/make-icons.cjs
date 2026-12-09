const sharp = require('sharp');

const glyph = `
  <rect x="7" y="9" width="2.5" height="14" rx="1" fill="white"/>
  <rect x="13.5" y="9" width="2.5" height="14" rx="1" fill="white"/>
  <rect x="7" y="14.5" width="9" height="3" rx="1" fill="white"/>
  <rect x="18" y="9" width="2.5" height="14" rx="1" fill="white"/>
  <polygon points="20.5,12 23,14.5 20.5,17" fill="white"/>
  <polygon points="20.5,17 23,19.5 23,23 20.5,20.5" fill="white"/>
  <circle cx="26" cy="8" r="2" fill="#FCD34D"/>
`;

const buildSvg = (scale) =>
  '<svg width="32" height="32" viewBox="0 0 32 32" xmlns="http://www.w3.org/2000/svg">' +
  '<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">' +
  '<stop offset="0%" stop-color="#2563EB"/><stop offset="100%" stop-color="#7C3AED"/>' +
  '</linearGradient></defs>' +
  '<rect width="32" height="32" fill="url(#g)"/>' +
  `<g transform="translate(16,16) scale(${scale}) translate(-16,-16)">${glyph}</g>` +
  '</svg>';

(async () => {
  const make = async (file, size, scale) => {
    await sharp(Buffer.from(buildSvg(scale))).resize(size, size).png().toFile('public/icons/' + file);
    console.log(file, size);
  };
  await make('icon-192.png', 192, 0.72);
  await make('icon-512.png', 512, 0.72);
  await make('maskable-512.png', 512, 0.55);
  await make('apple-touch-icon.png', 180, 0.72);
})();
