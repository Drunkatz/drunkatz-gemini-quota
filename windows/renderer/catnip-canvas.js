(function (root) {
  function ratioColor(r) {
    if (r >= 0.65) return '#34F5B5';
    if (r >= 0.30) return '#FFB84D';
    if (r > 0.08) return '#FF8A4C';
    return '#FF5E7E';
  }

  function drawLeaf(ctx, x, y, s, color) {
    ctx.save();
    ctx.fillStyle = color;
    ctx.beginPath();
    ctx.moveTo(x, y - s * 0.72);
    ctx.quadraticCurveTo(x + s * 0.78, y - s * 0.1, x, y + s * 0.68);
    ctx.quadraticCurveTo(x - s * 0.78, y - s * 0.1, x, y - s * 0.72);
    ctx.closePath();
    ctx.fill();
    ctx.strokeStyle = 'rgba(255,255,255,0.45)';
    ctx.lineWidth = Math.max(1.2, s * 0.12);
    ctx.beginPath();
    ctx.moveTo(x, y - s * 0.35);
    ctx.lineTo(x, y + s * 0.45);
    ctx.stroke();
    ctx.restore();
  }

  function drawSweat(ctx, x, y, s, color) {
    ctx.save();
    ctx.fillStyle = color;
    ctx.beginPath();
    ctx.moveTo(x, y - s);
    ctx.quadraticCurveTo(x + s * 0.85, y + s * 0.25, x, y + s * 0.85);
    ctx.quadraticCurveTo(x - s * 0.85, y + s * 0.25, x, y - s);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
  }

  function drawSpiralEye(ctx, cx, cy, r, angleRad, color) {
    ctx.save();
    ctx.fillStyle = '#FFFFFF';
    ctx.beginPath();
    ctx.arc(cx, cy, r * 1.06, 0, Math.PI * 2);
    ctx.fill();

    ctx.translate(cx, cy);
    ctx.rotate(angleRad);
    ctx.strokeStyle = color;
    ctx.lineWidth = Math.max(1.8, r * 0.22);
    ctx.lineCap = 'round';
    ctx.beginPath();
    const turns = 2.1;
    const pts = 34;
    for (let i = 0; i <= pts; i++) {
      const t = i / pts;
      const rad = r * 0.88 * t;
      const th = t * turns * Math.PI * 2;
      const px = Math.cos(th) * rad;
      const py = Math.sin(th) * rad;
      if (i === 0) ctx.moveTo(px, py);
      else ctx.lineTo(px, py);
    }
    ctx.stroke();
    ctx.restore();
  }

  function drawXEye(ctx, cx, cy, r, color) {
    ctx.save();
    ctx.fillStyle = '#FFFFFF';
    ctx.beginPath();
    ctx.arc(cx, cy, r * 1.12, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = color;
    ctx.lineWidth = Math.max(2.3, r * 0.34);
    ctx.lineCap = 'round';
    const d = r * 0.62;
    ctx.beginPath();
    ctx.moveTo(cx - d, cy - d);
    ctx.lineTo(cx + d, cy + d);
    ctx.moveTo(cx + d, cy - d);
    ctx.lineTo(cx - d, cy + d);
    ctx.stroke();
    ctx.restore();
  }

  function roundRectPath(ctx, x, y, w, h, r) {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.lineTo(x + w - r, y);
    ctx.quadraticCurveTo(x + w, y, x + w, y + r);
    ctx.lineTo(x + w, y + h - r);
    ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    ctx.lineTo(x + r, y + h);
    ctx.quadraticCurveTo(x, y + h, x, y + h - r);
    ctx.lineTo(x, y + r);
    ctx.quadraticCurveTo(x, y, x + r, y);
    ctx.closePath();
  }

  function drawCatnipCat(canvas, ratio, tMs, isListening) {
    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    const cssW = canvas.clientWidth || 150;
    const cssH = canvas.clientHeight || 150;
    if (canvas.width !== Math.round(cssW * dpr) || canvas.height !== Math.round(cssH * dpr)) {
      canvas.width = Math.round(cssW * dpr);
      canvas.height = Math.round(cssH * dpr);
    }
    ctx.save();
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, cssW, cssH);

    const w = cssW;
    const h = cssH;
    const cx = w * 0.5;
    const clamped = Math.max(0, Math.min(1, ratio));
    const stage = clamped >= 0.85 ? 'OVERFLOWING' : clamped >= 0.35 ? 'CHILL' : clamped >= 0.10 ? 'WITHDRAWAL' : 'KO_EMPTY';
    const potionColor = ratioColor(clamped);
    const t = tMs / 1000;

    const floatY = stage === 'KO_EMPTY' ? 3 + Math.sin(t * 2) * 1.5 : Math.sin(t * (stage === 'WITHDRAWAL' ? 28 : 3.4)) * (stage === 'WITHDRAWAL' ? 2.2 : 3.5);
    const cy = h * 0.5 + floatY;
    const wobbleDeg =
      stage === 'OVERFLOWING' ? Math.sin(t * 3.8) * 9 :
      stage === 'CHILL' ? Math.sin(t * 2.2) * 5 :
      stage === 'WITHDRAWAL' ? Math.sin(t * 42) * 4.5 :
      13 + Math.sin(t * 1.6) * 3;

    // 1. Ambient aura + quota ring
    const grad = ctx.createRadialGradient(cx, cy, w * 0.05, cx, cy, w * 0.49);
    const auraColor = isListening ? '#A78BFA' : potionColor;
    grad.addColorStop(0, auraColor + (stage === 'OVERFLOWING' ? '5C' : '3D'));
    grad.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(cx, cy, w * 0.49, 0, Math.PI * 2);
    ctx.fill();

    const ringR = w * 0.44;
    ctx.strokeStyle = 'rgba(255,255,255,0.12)';
    ctx.lineWidth = w * 0.032;
    ctx.beginPath();
    ctx.arc(cx, h * 0.5, ringR, 0, Math.PI * 2);
    ctx.stroke();

    ctx.strokeStyle = auraColor;
    ctx.lineWidth = w * 0.04;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.arc(cx, h * 0.5, ringR, -Math.PI / 2, -Math.PI / 2 + Math.max(0.14, Math.PI * 2 * clamped));
    ctx.stroke();

    // 2. Particles per comedy stage
    const p = (t * 0.45) % 1;
    if (stage === 'OVERFLOWING') {
      for (let i = 0; i < 4; i++) {
        const pi = (p + i * 0.25) % 1;
        const lx = w * (0.16 + i * 0.22) + Math.sin(pi * Math.PI * 2) * w * 0.04;
        const ly = h * 0.34 - pi * h * 0.24;
        drawLeaf(ctx, lx, ly, w * 0.068, `rgba(52,245,181,${Math.max(0.2, 1 - pi)})`);
      }
      ctx.fillStyle = '#FFF066';
      ctx.beginPath();
      ctx.arc(w * 0.17, h * 0.28 + floatY, w * 0.022, 0, Math.PI * 2);
      ctx.fill();
    } else if (stage === 'CHILL') {
      drawLeaf(ctx, w * 0.20, h * 0.26 - p * h * 0.14, w * 0.055, `rgba(52,245,181,${1 - p})`);
      const p2 = (p + 0.5) % 1;
      drawLeaf(ctx, w * 0.80, h * 0.28 - p2 * h * 0.14, w * 0.05, `rgba(124,250,201,${1 - p2})`);
    } else if (stage === 'WITHDRAWAL') {
      drawSweat(ctx, w * 0.17, h * 0.26 + p * h * 0.12, w * 0.04, `rgba(34,211,238,${1 - p})`);
      const p2 = (p + 0.5) % 1;
      drawSweat(ctx, w * 0.83, h * 0.30 + p2 * h * 0.12, w * 0.036, `rgba(34,211,238,${1 - p2})`);
    } else {
      // Floating cat soul drifting out of head!!
      const sy = h * 0.29 - p * h * 0.21;
      const sx = w * 0.76 + Math.sin(p * Math.PI * 2) * w * 0.035;
      const sa = Math.max(0.25, 1 - p * 0.75);
      ctx.fillStyle = `rgba(255,255,255,${sa * 0.88})`;
      ctx.beginPath();
      ctx.arc(sx, sy, w * 0.062, 0, Math.PI * 2);
      ctx.fill();
      ctx.beginPath();
      ctx.ellipse(sx, sy + h * 0.04, w * 0.048, h * 0.04, 0, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = `rgba(15,23,42,${sa})`;
      ctx.beginPath();
      ctx.arc(sx - w * 0.02, sy - w * 0.005, w * 0.011, 0, Math.PI * 2);
      ctx.arc(sx + w * 0.02, sy - w * 0.005, w * 0.011, 0, Math.PI * 2);
      ctx.fill();
    }

    // 3. Cat + Jar
    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate((wobbleDeg * Math.PI) / 180);
    ctx.translate(-cx, -cy);

    const fur = stage === 'KO_EMPTY' ? '#E5DFD7' : '#F6EFE6';
    const furShade = '#DDCFC0';
    const earIn = stage === 'KO_EMPTY' ? '#D49BA8' : '#FF93A9';
    const earTipY = stage === 'KO_EMPTY' ? h * 0.23 : h * 0.16;

    // Ears
    ctx.fillStyle = fur;
    ctx.beginPath();
    ctx.moveTo(w * 0.28, h * 0.40);
    ctx.lineTo(stage === 'KO_EMPTY' ? w * 0.22 : w * 0.30, earTipY);
    ctx.lineTo(w * 0.45, h * 0.28);
    ctx.closePath();
    ctx.fill();

    ctx.beginPath();
    ctx.moveTo(w * 0.72, h * 0.40);
    ctx.lineTo(stage === 'KO_EMPTY' ? w * 0.78 : w * 0.70, earTipY);
    ctx.lineTo(w * 0.55, h * 0.28);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = earIn;
    ctx.beginPath();
    ctx.moveTo(w * 0.31, h * 0.36);
    ctx.lineTo(stage === 'KO_EMPTY' ? w * 0.26 : w * 0.325, earTipY + h * 0.05);
    ctx.lineTo(w * 0.42, h * 0.29);
    ctx.closePath();
    ctx.fill();

    ctx.beginPath();
    ctx.moveTo(w * 0.69, h * 0.36);
    ctx.lineTo(stage === 'KO_EMPTY' ? w * 0.74 : w * 0.675, earTipY + h * 0.05);
    ctx.lineTo(w * 0.58, h * 0.29);
    ctx.closePath();
    ctx.fill();

    if (stage !== 'KO_EMPTY') {
      drawLeaf(ctx, w * 0.66, h * 0.20, w * 0.075, '#34F5B5');
    }

    // Head
    ctx.fillStyle = fur;
    ctx.beginPath();
    ctx.ellipse(cx, h * 0.42, w * 0.26, h * 0.18, 0, 0, Math.PI * 2);
    ctx.fill();

    // Forehead stripes
    ctx.strokeStyle = '#D5C1AE';
    ctx.lineCap = 'round';
    ctx.lineWidth = w * 0.02;
    ctx.beginPath();
    ctx.moveTo(cx, h * 0.25); ctx.lineTo(cx, h * 0.31);
    ctx.moveTo(cx - w * 0.05, h * 0.26); ctx.lineTo(cx - w * 0.04, h * 0.305);
    ctx.moveTo(cx + w * 0.05, h * 0.26); ctx.lineTo(cx + w * 0.04, h * 0.305);
    ctx.stroke();

    // Cheeks
    ctx.fillStyle = stage === 'OVERFLOWING' ? 'rgba(255,77,141,0.75)' : stage === 'KO_EMPTY' ? 'rgba(148,163,184,0.35)' : 'rgba(255,107,157,0.55)';
    ctx.beginPath();
    ctx.ellipse(w * 0.325, h * 0.46, w * 0.055, h * 0.03, 0, 0, Math.PI * 2);
    ctx.ellipse(w * 0.675, h * 0.46, w * 0.055, h * 0.03, 0, 0, Math.PI * 2);
    ctx.fill();

    // Eyes
    const eyeR = w * 0.064;
    if (stage === 'KO_EMPTY') {
      drawXEye(ctx, w * 0.39, h * 0.395, eyeR * 0.85, '#FF5E7E');
      drawXEye(ctx, w * 0.61, h * 0.395, eyeR * 0.85, '#FF5E7E');
    } else {
      const spSpeed = stage === 'WITHDRAWAL' ? 7 : stage === 'OVERFLOWING' ? 4.5 : 2.3;
      const spCol = stage === 'OVERFLOWING' ? '#00B894' : stage === 'WITHDRAWAL' ? '#FF5E7E' : '#102A43';
      drawSpiralEye(ctx, w * 0.39, h * 0.395, eyeR, t * spSpeed, spCol);
      drawSpiralEye(ctx, w * 0.61, h * 0.395, eyeR, -t * spSpeed, spCol);
    }

    // Nose & Mouth
    ctx.fillStyle = '#FF7A9A';
    ctx.beginPath();
    ctx.arc(cx, h * 0.445, w * 0.02, 0, Math.PI * 2);
    ctx.fill();

    ctx.strokeStyle = '#334155';
    ctx.lineWidth = w * 0.018;
    ctx.lineCap = 'round';
    if (stage === 'KO_EMPTY') {
      ctx.beginPath();
      ctx.moveTo(cx - w * 0.065, h * 0.495);
      ctx.quadraticCurveTo(cx - w * 0.03, h * 0.465, cx, h * 0.492);
      ctx.quadraticCurveTo(cx + w * 0.03, h * 0.465, cx + w * 0.065, h * 0.495);
      ctx.stroke();
      ctx.fillStyle = '#FF7A9A';
      ctx.beginPath();
      ctx.ellipse(cx + w * 0.04, h * 0.50, w * 0.024, h * 0.016, 0.3, 0, Math.PI * 2);
      ctx.fill();
    } else if (stage === 'WITHDRAWAL') {
      ctx.beginPath();
      ctx.ellipse(cx, h * 0.488, w * 0.032, h * 0.022, 0, 0, Math.PI * 2);
      ctx.stroke();
    } else {
      ctx.beginPath();
      ctx.moveTo(cx - w * 0.055, h * 0.47);
      ctx.quadraticCurveTo(cx - w * 0.025, h * 0.505, cx, h * 0.472);
      ctx.quadraticCurveTo(cx + w * 0.025, h * 0.505, cx + w * 0.055, h * 0.47);
      ctx.stroke();
      ctx.fillStyle = '#FF7A9A';
      ctx.beginPath();
      ctx.ellipse(cx, h * 0.50, w * 0.022, h * 0.019, 0, 0, Math.PI * 2);
      ctx.fill();
      if (stage === 'OVERFLOWING') {
        ctx.fillStyle = '#22D3EE';
        ctx.beginPath();
        ctx.arc(cx + w * 0.042, h * 0.505, w * 0.016, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // Whiskers
    ctx.strokeStyle = '#94A3B8';
    ctx.lineWidth = w * 0.012;
    ctx.beginPath();
    ctx.moveTo(w * 0.18, h * 0.43); ctx.lineTo(w * 0.27, h * 0.44);
    ctx.moveTo(w * 0.17, h * 0.47); ctx.lineTo(w * 0.27, h * 0.465);
    ctx.moveTo(w * 0.82, h * 0.43); ctx.lineTo(w * 0.73, h * 0.44);
    ctx.moveTo(w * 0.83, h * 0.47); ctx.lineTo(w * 0.73, h * 0.465);
    ctx.stroke();

    // 4. Glass Quota Jar
    const jarLeft = w * 0.31;
    const jarTop = h * 0.53;
    const jarW = w * 0.38;
    const jarH = h * 0.33;
    const jarR = w * 0.07;

    // Lid rim
    ctx.fillStyle = '#CBD5E1';
    roundRectPath(ctx, jarLeft + jarW * 0.12, jarTop - h * 0.035, jarW * 0.76, h * 0.045, w * 0.02);
    ctx.fill();

    // Jar dark interior
    ctx.fillStyle = 'rgba(13,27,42,0.88)';
    roundRectPath(ctx, jarLeft, jarTop, jarW, jarH, jarR);
    ctx.fill();

    // Clipped liquid inside jar
    ctx.save();
    roundRectPath(ctx, jarLeft, jarTop, jarW, jarH, jarR);
    ctx.clip();
    if (clamped > 0.02) {
      const liqH = jarH * (0.06 + 0.94 * clamped);
      const liqTop = jarTop + jarH - liqH;
      const liqGrad = ctx.createLinearGradient(0, liqTop, 0, jarTop + jarH);
      liqGrad.addColorStop(0, potionColor);
      liqGrad.addColorStop(1, potionColor + '99');
      ctx.fillStyle = liqGrad;
      ctx.beginPath();
      ctx.moveTo(jarLeft, jarTop + jarH);
      ctx.lineTo(jarLeft, liqTop);
      for (let i = 0; i <= 14; i++) {
        const u = i / 14;
        const px = jarLeft + jarW * u;
        const py = liqTop + Math.sin(t * 4.5 + u * Math.PI * 2) * h * 0.02;
        ctx.lineTo(px, py);
      }
      ctx.lineTo(jarLeft + jarW, jarTop + jarH);
      ctx.closePath();
      ctx.fill();

      // Fizz bubbles
      ctx.fillStyle = 'rgba(255,255,255,0.55)';
      ctx.beginPath();
      ctx.arc(jarLeft + jarW * 0.34, jarTop + jarH - p * liqH, w * 0.016, 0, Math.PI * 2);
      ctx.arc(jarLeft + jarW * 0.66, jarTop + jarH - ((p + 0.45) % 1) * liqH, w * 0.012, 0, Math.PI * 2);
      ctx.fill();
    } else {
      ctx.fillStyle = 'rgba(148,163,184,0.45)';
      ctx.beginPath();
      ctx.arc(jarLeft + jarW * 0.45, jarTop + jarH * 0.89, w * 0.014, 0, Math.PI * 2);
      ctx.arc(jarLeft + jarW * 0.61, jarTop + jarH * 0.92, w * 0.011, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.restore();

    // OVERFLOWING CATNIP FOAM spilling out of the jar!!
    if (stage === 'OVERFLOWING') {
      const foamY = jarTop - h * 0.014;
      ctx.fillStyle = '#34F5B5';
      ctx.beginPath();
      ctx.arc(jarLeft + jarW * 0.25, foamY, w * 0.055, 0, Math.PI * 2);
      ctx.arc(jarLeft + jarW * 0.75, foamY, w * 0.052, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#7CFAC9';
      ctx.beginPath();
      ctx.arc(jarLeft + jarW * 0.50, foamY - h * 0.018, w * 0.062, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#34F5B5';
      roundRectPath(ctx, jarLeft + jarW * 0.72, jarTop, w * 0.042, h * 0.11 + Math.sin(t * 4) * h * 0.015, w * 0.02);
      ctx.fill();
      drawLeaf(ctx, jarLeft + jarW * 0.50, foamY - h * 0.05, w * 0.06, '#00E676');
    }

    // Jar outline & shine
    ctx.strokeStyle = potionColor;
    ctx.lineWidth = w * 0.022;
    roundRectPath(ctx, jarLeft, jarTop, jarW, jarH, jarR);
    ctx.stroke();

    ctx.strokeStyle = 'rgba(255,255,255,0.45)';
    ctx.lineWidth = w * 0.018;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(jarLeft + jarW * 0.16, jarTop + jarH * 0.14);
    ctx.lineTo(jarLeft + jarW * 0.16, jarTop + jarH * 0.62);
    ctx.stroke();

    // Paws holding jar
    ctx.fillStyle = furShade;
    ctx.beginPath();
    ctx.ellipse(jarLeft - w * 0.005, jarTop + jarH * 0.36, w * 0.062, h * 0.052, 0, 0, Math.PI * 2);
    ctx.ellipse(jarLeft + jarW + w * 0.005, jarTop + jarH * 0.36, w * 0.062, h * 0.052, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = fur;
    ctx.beginPath();
    ctx.ellipse(jarLeft, jarTop + jarH * 0.34, w * 0.056, h * 0.046, 0, 0, Math.PI * 2);
    ctx.ellipse(jarLeft + jarW, jarTop + jarH * 0.34, w * 0.056, h * 0.046, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.restore();
    ctx.restore();
  }

  root.CatnipCanvas = { drawCatnipCat, ratioColor };
})(typeof self !== 'undefined' ? self : this);
