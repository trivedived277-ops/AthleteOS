'use strict';

window.AOS = (() => {
  const SVG_NS = 'http://www.w3.org/2000/svg';
  let csrfToken = null;
  let toastTimer = null;

  const $ = id => document.getElementById(id);

  function el(tag, attrs = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
      if (v === null || v === undefined || v === false) continue;
      if (k === 'class') node.className = v;
      else if (k === 'text') node.textContent = v;
      else if (k.startsWith('on') && typeof v === 'function') {
        node.addEventListener(k.slice(2).toLowerCase(), v);
      } else if (v === true) node.setAttribute(k, '');
      else node.setAttribute(k, String(v));
    }
    for (const child of children.flat()) {
      if (child === null || child === undefined || child === false) continue;
      node.append(typeof child === 'string' || typeof child === 'number'
        ? document.createTextNode(String(child))
        : child);
    }
    return node;
  }

  function svgEl(tag, attrs = {}, ...children) {
    const node = document.createElementNS(SVG_NS, tag);
    for (const [k, v] of Object.entries(attrs)) {
      if (v !== null && v !== undefined) node.setAttribute(k, String(v));
    }
    for (const c of children.flat()) {
      if (c) node.append(c);
    }
    return node;
  }

  function notify(message, type = 'info') {
    const toast = $('toast');
    if (!toast) return;
    toast.textContent = message;
    toast.className = 'toast' + (type === 'error' ? ' toast-error' : type === 'success' ? ' toast-success' : '');
    toast.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { toast.hidden = true; }, 4500);
  }

  async function refreshCsrf() {
    const res = await fetch('/api/auth/csrf', { credentials: 'same-origin' });
    if (!res.ok) throw new Error('Unable to initialize security token.');
    csrfToken = await res.json();
    return csrfToken;
  }

  async function api(path, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const headers = new Headers(options.headers || {});
    let body = options.body;

    if (method !== 'GET' && method !== 'HEAD') {
      const token = await refreshCsrf();
      headers.set(token.headerName, token.token);
      if (options.form) {
        headers.set('Content-Type', 'application/x-www-form-urlencoded');
        body = new URLSearchParams(options.body || {});
      } else if (body !== undefined && typeof body !== 'string') {
        headers.set('Content-Type', 'application/json');
        body = JSON.stringify(body);
      }
    }

    const res = await fetch(path, {
      method,
      headers,
      body,
      credentials: 'same-origin'
    });

    const text = await res.text();
    let data = null;
    if (text) {
      try { data = JSON.parse(text); } catch { data = null; }
    }

    if (!res.ok) {
      const msg = (data && data.message) || `Request failed (${res.status}).`;
      const err = new Error(msg);
      err.status = res.status;
      err.data = data;
      throw err;
    }
    return data;
  }

  function fmtDateTime(value) {
    if (!value) return '—';
    return String(value).replace('T', ' ').slice(0, 16);
  }

  function fmtDate(value) {
    if (!value) return '—';
    return String(value).slice(0, 10);
  }

  function fmtNumber(value) {
    if (value === null || value === undefined || value === '') return '—';
    const n = Number(value);
    if (Number.isNaN(n)) return String(value);
    return Number.isInteger(n) ? n.toLocaleString() : n.toLocaleString(undefined, { maximumFractionDigits: 4 });
  }

  function toInputDateTime(value) {
    if (!value) return '';
    return String(value).slice(0, 16);
  }

  function badgeClass(status) {
    switch (String(status || '').toUpperCase()) {
      case 'COMPLETED':
      case 'APPROVED':
      case 'SUCCESS':
      case 'ROLE_ADMIN':
        return 'badge-success';
      case 'UPCOMING':
      case 'SCHEDULED':
      case 'HIGH':
      case 'ROLE_COACH':
      case 'ROLE_ATHLETE':
        return 'badge-gold';
      case 'PENDING':
      case 'ONGOING':
      case 'MEDIUM':
        return 'badge-warn';
      case 'CANCELLED':
      case 'REJECTED':
      case 'FAILURE':
      case 'DISABLED':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  }

  function badge(text, forcedClass) {
    return el('span', { class: `badge ${forcedClass || badgeClass(text)}`, text: String(text || '').replace('ROLE_', '') });
  }

  function rankPill(rank) {
    const cls = rank === 1 ? 'rank-1' : rank === 2 ? 'rank-2' : rank === 3 ? 'rank-3' : '';
    return el('span', { class: `rank-pill ${cls}`, text: rank });
  }

  function kpiCard(label, value, meta = '') {
    return el('div', { class: 'kpi-card' },
      el('div', { class: 'kpi-label', text: label }),
      el('div', { class: 'kpi-value', text: value }),
      meta ? el('div', { class: 'kpi-meta', text: meta }) : null
    );
  }

  function emptyState(text) {
    return el('div', { class: 'empty-state', text });
  }

  function buildTable(headers, rows) {
    if (!rows.length) return emptyState('No records to display yet.');
    return el('div', { class: 'table-wrap' },
      el('table', {},
        el('thead', {}, el('tr', {}, headers.map(h => el('th', { text: h })))),
        el('tbody', {}, rows.map(cells => el('tr', {}, cells.map(c => el('td', {}, c)))))
      )
    );
  }

  function renderWeeklyBarChart(buckets) {
    if (!buckets || !buckets.length) return emptyState('No weekly session history yet.');
    const width = 560;
    const height = 210;
    const padL = 36;
    const padR = 12;
    const padT = 18;
    const padB = 34;
    const chartW = width - padL - padR;
    const chartH = height - padT - padB;
    const maxVal = Math.max(30, ...buckets.map(b => b.completedMinutes || 0));

    const svg = svgEl('svg', { viewBox: `0 0 ${width} ${height}`, class: 'chart-svg', role: 'img', 'aria-label': 'Weekly completed training minutes' });

    for (let i = 0; i <= 3; i++) {
      const y = padT + (chartH / 3) * i;
      const val = Math.round(maxVal - (maxVal / 3) * i);
      svg.append(
        svgEl('line', { x1: padL, x2: width - padR, y1: y, y2: y, stroke: '#262A32', 'stroke-width': 1 }),
        svgEl('text', { x: padL - 6, y: y + 4, fill: '#79766F', 'font-size': 10, 'text-anchor': 'end' }, val)
      );
    }

    const slot = chartW / buckets.length;
    const barW = Math.min(38, slot * 0.56);

    buckets.forEach((b, idx) => {
      const mins = b.completedMinutes || 0;
      const h = (mins / maxVal) * chartH;
      const x = padL + slot * idx + (slot - barW) / 2;
      const y = padT + chartH - h;

      const bar = svgEl('rect', {
        x, y: Math.min(y, padT + chartH - 2),
        width: barW, height: Math.max(h, 2),
        rx: 5,
        fill: mins > 0 ? '#C5A059' : '#262A32',
        opacity: mins > 0 ? 0.92 : 0.7,
        class: 'chart-bar',
        style: `animation-delay:${idx * 55}ms`
      });
      bar.append(svgEl('title', {}, `${b.weekLabel}: ${mins} min (${b.completedSessions}/${b.sessions} sessions)`));
      svg.append(bar);

      if (mins > 0) {
        svg.append(svgEl('text', {
          x: x + barW / 2, y: y - 5,
          fill: '#F4F2ED', 'font-size': 10, 'text-anchor': 'middle'
        }, mins));
      }

      svg.append(svgEl('text', {
        x: x + barW / 2, y: height - 10,
        fill: '#A9A69E', 'font-size': 10, 'text-anchor': 'middle'
      }, b.weekLabel));
    });

    return el('div', { class: 'chart-box' }, svg);
  }

  function renderLineChart(series) {
    if (!series || !series.points || !series.points.length) {
      return emptyState('Log at least one performance reading to see trend analytics.');
    }
    const pts = series.points;
    const width = 560;
    const height = 210;
    const padL = 48;
    const padR = 18;
    const padT = 20;
    const padB = 34;
    const chartW = width - padL - padR;
    const chartH = height - padT - padB;

    const vals = pts.map(p => Number(p.value));
    let minV = Math.min(...vals);
    let maxV = Math.max(...vals);
    if (minV === maxV) { minV -= 1; maxV += 1; }
    const range = maxV - minV;

    const coords = pts.map((p, i) => ({
      x: padL + (pts.length === 1 ? chartW / 2 : (chartW * i) / (pts.length - 1)),
      y: padT + chartH - ((Number(p.value) - minV) / range) * chartH,
      value: Number(p.value),
      date: fmtDate(p.recordedAt)
    }));

    const svg = svgEl('svg', { viewBox: `0 0 ${width} ${height}`, class: 'chart-svg', role: 'img', 'aria-label': `${series.metricName} trend chart` });

    for (let i = 0; i <= 3; i++) {
      const y = padT + (chartH / 3) * i;
      const v = maxV - (range / 3) * i;
      svg.append(
        svgEl('line', { x1: padL, x2: width - padR, y1: y, y2: y, stroke: '#262A32', 'stroke-width': 1 }),
        svgEl('text', { x: padL - 6, y: y + 4, fill: '#79766F', 'font-size': 10, 'text-anchor': 'end' }, v.toFixed(1))
      );
    }

    if (coords.length > 1) {
      const d = coords.map((c, i) => `${i === 0 ? 'M' : 'L'}${c.x.toFixed(1)},${c.y.toFixed(1)}`).join(' ');
      const areaD = `${d} L${coords[coords.length - 1].x.toFixed(1)},${padT + chartH} L${coords[0].x.toFixed(1)},${padT + chartH} Z`;
      const pathLen = 1400;
      svg.append(
        svgEl('path', { d: areaD, fill: 'rgba(197, 160, 89, 0.12)' }),
        svgEl('path', {
          d, fill: 'none', stroke: '#C5A059', 'stroke-width': 2.5,
          'stroke-linecap': 'round', 'stroke-linejoin': 'round',
          'stroke-dasharray': pathLen, 'stroke-dashoffset': pathLen,
          class: 'chart-line'
        })
      );
    }

    coords.forEach((c, i) => {
      const dot = svgEl('circle', { cx: c.x, cy: c.y, r: 4.5, fill: '#0B0D10', stroke: '#D9B774', 'stroke-width': 2 });
      dot.append(svgEl('title', {}, `${c.date}: ${c.value} ${series.unit}`));
      svg.append(dot);
      if (i === 0 || i === coords.length - 1 || coords.length <= 6) {
        svg.append(svgEl('text', { x: c.x, y: height - 10, fill: '#A9A69E', 'font-size': 10, 'text-anchor': 'middle' }, c.date.slice(5)));
      }
    });

    return el('div', { class: 'chart-box' }, svg);
  }

  function renderMeterBars(entries, fillClass = '') {
    const list = Object.entries(entries || {});
    if (!list.length) return emptyState('No distribution data available yet.');
    const maxVal = Math.max(1, ...list.map(([, v]) => Number(v) || 0));
    return el('div', { class: 'meter-list' },
      list.map(([label, value], i) => {
        const pct = Math.round(((Number(value) || 0) / maxVal) * 100);
        return el('div', {},
          el('div', { class: 'meter-row-head' },
            el('span', { text: label.replace('ROLE_', '') }),
            el('strong', { text: fmtNumber(value) })
          ),
          el('div', { class: 'meter-track' },
            el('div', {
              class: `meter-fill ${fillClass}`,
              style: `width:${Math.max(pct, Number(value) > 0 ? 4 : 0)}%;animation-delay:${i * 70}ms`
            })
          )
        );
      })
    );
  }

  function openModal(title, subtitle, contentNode) {
    closeModal();
    const prevFocus = document.activeElement;
    const backdrop = el('div', {
      id: 'active-modal',
      class: 'modal-backdrop',
      role: 'dialog',
      'aria-modal': 'true',
      'aria-label': title
    });

    const closeBtn = el('button', {
      type: 'button',
      class: 'btn btn-ghost btn-sm',
      text: 'Close',
      'aria-label': 'Close dialog',
      onClick: closeModal
    });

    const panel = el('div', { class: 'modal-panel' },
      el('div', { class: 'modal-head' },
        el('div', {},
          el('h2', { text: title }),
          subtitle ? el('p', { class: 'panel-note', style: 'margin:4px 0 0', text: subtitle }) : null
        ),
        closeBtn
      ),
      contentNode
    );

    backdrop.addEventListener('click', e => {
      if (e.target === backdrop) closeModal();
    });
    backdrop._prevFocus = prevFocus;
    backdrop.append(panel);
    document.body.append(backdrop);
    closeBtn.focus();
  }

  function closeModal() {
    const existing = $('active-modal');
    if (existing) {
      const prev = existing._prevFocus;
      existing.remove();
      if (prev && typeof prev.focus === 'function') prev.focus();
    }
  }

  document.addEventListener('keydown', e => {
    if (e.key === 'Escape') closeModal();
  });

  function bindForm(form, handler) {
    form.addEventListener('submit', async e => {
      e.preventDefault();
      const btn = form.querySelector('button[type="submit"], button:not([type])');
      if (btn) btn.disabled = true;
      try {
        await handler(Object.fromEntries(new FormData(form)), form);
      } catch (err) {
        notify(err.message || 'Operation failed.', 'error');
      } finally {
        if (btn) btn.disabled = false;
      }
    });
    return form;
  }

  return {
    $, el, notify, api, refreshCsrf,
    fmtDateTime, fmtDate, fmtNumber, toInputDateTime,
    badge, badgeClass, rankPill, kpiCard, emptyState, buildTable,
    renderWeeklyBarChart, renderLineChart, renderMeterBars,
    openModal, closeModal, bindForm
  };
})();
