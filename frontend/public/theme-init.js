// Applies the saved theme before first paint (avoids a light "flash" in dark mode).
// External file (not an inline <script>) so the Content-Security-Policy can stay "script-src 'self'".
try {
  var t = localStorage.getItem('sf-theme');
  if (t) document.documentElement.setAttribute('data-theme', t);
} catch (e) {}
