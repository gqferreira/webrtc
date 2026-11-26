(() => {
  'use strict';

  const METRICS = {
    latencyMs: { label: 'Latência', unit: 'ms', decimals: 2 },
    jitterAudioMs: { label: 'Jitter de áudio', unit: 'ms', decimals: 2 },
    jitterVideoMs: { label: 'Jitter de vídeo', unit: 'ms', decimals: 2 },
    packetLossPercent: { label: 'Perda de pacotes na recepção', unit: '%', decimals: 4 },
    packetsLost: { label: 'Pacotes perdidos', unit: '', decimals: 0 },
    packetsReceived: { label: 'Pacotes recebidos', unit: '', decimals: 0 },
    packetsSent: { label: 'Pacotes enviados', unit: '', decimals: 0 },
    bitrateAudioKbps: { label: 'Bitrate de áudio', unit: 'kbps', decimals: 2 },
    bitrateVideoKbps: { label: 'Bitrate de vídeo', unit: 'kbps', decimals: 2 },
    videoWidth: { label: 'Largura do vídeo', unit: 'px', decimals: 0 },
    videoHeight: { label: 'Altura do vídeo', unit: 'px', decimals: 0 },
    videoFps: { label: 'FPS do vídeo', unit: 'fps', decimals: 2 }
  };

  const SOURCE_METRIC_KEYS = [
    'latencyMs',
    'jitterAudioMs',
    'jitterVideoMs',
    'packetsLost',
    'packetsReceived',
    'packetsSent',
    'bitrateAudioKbps',
    'bitrateVideoKbps',
    'videoWidth',
    'videoHeight',
    'videoFps'
  ];

  const AVERAGE_KEYS = [
    'latencyMs',
    'jitterAudioMs',
    'jitterVideoMs',
    'bitrateAudioKbps',
    'bitrateVideoKbps',
    'videoFps'
  ];

  const TOTAL_KEYS = ['packetsLost', 'packetsReceived', 'packetsSent'];

  const SUMMARY_ORDER = [
    'latencyMs',
    'jitterAudioMs',
    'jitterVideoMs',
    'packetLossPercent',
    'videoResolution',
    'videoFps',
	'bitrateAudioKbps',
    'bitrateVideoKbps',
    'packetsLost',
    'packetsReceived',
    'packetsSent'
    
  ];

  const GROUPS = [
    {
      id: 'quality',
      title: 'Latência e jitter',
      label: 'Latência / jitter',
      keys: ['latencyMs', 'jitterAudioMs', 'jitterVideoMs']
    },
    {
      id: 'packets',
      title: 'Contadores de pacotes',
      label: 'Pacotes',
      keys: ['packetsReceived', 'packetsSent', 'packetsLost']
    },
    {
      id: 'bitrate',
      title: 'Bitrate de áudio e vídeo',
      label: 'Bitrate',
      keys: ['bitrateAudioKbps', 'bitrateVideoKbps']
    },
    {
      id: 'video',
      title: 'Métricas de vídeo',
      label: 'Vídeo',
      keys: ['videoWidth', 'videoHeight', 'videoFps']
    }
  ];

  const COLORS = ['#70a5ff', '#61d6b2', '#ffb86b', '#ff7e8d', '#c59cff'];
  const compactNumberFormat = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 2 });

  const fileInput = document.querySelector('#fileInput');
  const status = document.querySelector('#status');
  const summarySection = document.querySelector('#summarySection');
  const chartSection = document.querySelector('#chartSection');
  const summaryGrid = document.querySelector('#summaryGrid');
  const fileInfo = document.querySelector('#fileInfo');
  const errorBox = document.querySelector('#errorBox');
  const tabs = document.querySelector('#metricTabs');
  const chartTitle = document.querySelector('#chartTitle');
  const canvas = document.querySelector('#statsChart');
  const legend = document.querySelector('#legend');
  const tooltip = document.querySelector('#tooltip');
  const ctx = canvas.getContext('2d');

  let rows = [];
  let currentGroup = GROUPS[0];
  let chartState = null;

  fileInput.addEventListener('change', async (event) => {
    const file = event.target.files?.[0];
    if (!file) return;

    hideError();
    setStatus(`Lendo ${file.name}...`);

    try {
      const raw = await file.text();
      const parsed = JSON.parse(raw);
      const result = normalizeData(parsed);
      rows = result.rows;

      if (!rows.length) {
        throw new Error('O arquivo não contém registros válidos.');
      }

      summarySection.classList.remove('hidden');
      chartSection.classList.remove('hidden');

      renderSummary(file);
      renderTabs();
      selectGroup(GROUPS[0]);

      const ignoredMessage = result.ignoredRows > 0
        ? ` ${result.ignoredRows.toLocaleString('pt-BR')} registro(s) sem timestamp válido foram ignorados.`
        : '';

      setStatus(
        `${rows.length.toLocaleString('pt-BR')} amostras carregadas com sucesso.${ignoredMessage}`,
        true
      );
    } catch (error) {
      rows = [];
      chartState = null;
      summarySection.classList.add('hidden');
      chartSection.classList.add('hidden');
      showError(error instanceof Error ? error.message : 'Não foi possível analisar o arquivo.');
      setStatus('Falha ao carregar o arquivo.');
    }
  });

  function normalizeData(parsed) {
    const source = Array.isArray(parsed)
      ? parsed
      : Array.isArray(parsed?.data)
        ? parsed.data
        : Array.isArray(parsed?.stats)
          ? parsed.stats
          : null;

    if (!source) {
      throw new Error(
        'Formato inválido: esperado um array JSON ou uma propriedade "data"/"stats" contendo um array.'
      );
    }

    const normalized = source
      .filter((item) => item && typeof item === 'object')
      .map((item, sourceIndex) => {
        const row = {
          _sourceIndex: sourceIndex,
          timestampMs: toNumber(item.timestampMs)
        };

        SOURCE_METRIC_KEYS.forEach((key) => {
          row[key] = toNumber(item[key]);
        });

        // Compatibilidade com arquivos antigos que usavam fps ou videoResolution.
        if (!Number.isFinite(row.videoFps)) {
          row.videoFps = toNumber(item.videoFps ?? item.fps);
        }
        if (!Number.isFinite(row.videoWidth) || !Number.isFinite(row.videoHeight)) {
          const resolution = typeof item.videoResolution === 'string'
            ? item.videoResolution.trim().match(/^(\d+)\s*[xX]\s*(\d+)$/)
            : null;
          if (resolution) {
            if (!Number.isFinite(row.videoWidth)) row.videoWidth = Number(resolution[1]);
            if (!Number.isFinite(row.videoHeight)) row.videoHeight = Number(resolution[2]);
          }
        }

        return row;
      });

    const validTimestampRows = normalized
      .filter((row) => Number.isFinite(row.timestampMs))
      .sort((a, b) => a.timestampMs - b.timestampMs || a._sourceIndex - b._sourceIndex);

    if (!validTimestampRows.length) {
      throw new Error('Nenhum registro possui um timestampMs numérico válido.');
    }

    const firstTimestamp = validTimestampRows[0].timestampMs;

    validTimestampRows.forEach((row, index) => {
      row._index = index;
      row._elapsedMs = Math.max(0, row.timestampMs - firstTimestamp);
      row.packetLossPercent = calculatePacketLossPercent(row.packetsLost, row.packetsReceived);
    });

    return {
      rows: validTimestampRows,
      ignoredRows: normalized.length - validTimestampRows.length
    };
  }

  function calculatePacketLossPercent(packetsLost, packetsReceived) {
    if (!Number.isFinite(packetsLost) || !Number.isFinite(packetsReceived)) {
      return null;
    }

    const safeLost = Math.max(0, packetsLost);
    const safeReceived = Math.max(0, packetsReceived);
    const expectedInboundPackets = safeReceived + safeLost;

    if (expectedInboundPackets === 0) return 0;

    return (safeLost / expectedInboundPackets) * 100;
  }

  function toNumber(value) {
    if (value === null || value === undefined || value === '') return null;

    const parsed = typeof value === 'number'
      ? value
      : Number(String(value).trim().replace(',', '.'));

    return Number.isFinite(parsed) ? parsed : null;
  }

  function renderSummary(file) {
    const cards = SUMMARY_ORDER.map((key) => {
      const meta = METRICS[key];

      if (key === 'packetLossPercent') {
        const periodLossPercent = getFinalPacketLossPercent(rows);

        return metricCard({
          name: 'Perda de pacotes no período',
          value: formatValue(periodLossPercent, meta),
          note: 'Pacotes perdidos ÷ (pacotes recebidos + pacotes perdidos) × 100. Não utiliza packetsSent.',
          highlight: Number.isFinite(periodLossPercent) && periodLossPercent > 0
        });
      }

      if (TOTAL_KEYS.includes(key)) {
        const total = getFinalCounterValue(rows, key);
        return metricCard({
          name: `Total — ${meta.label}`,
          value: formatValue(total, meta, 0),
          note: 'Valor final do contador cumulativo, que começa em zero.',
          highlight: key === 'packetsLost',
          total: true
        });
      }

      if (AVERAGE_KEYS.includes(key)) {
        const avg = average(rows.map((row) => row[key]));

        return metricCard({
          name: `Média — ${meta.label}`,
          value: formatValue(avg, meta),
          note: 'Média calculada ignorando valores nulos.'
        });
      }

      if (key === 'videoResolution') {
        const resolution = getFinalResolution(rows);
        return metricCard({
          name: 'Resolução final do vídeo',
          value: resolution || 'N/D',
          note: 'Últimos valores válidos de largura e altura.'
        });
      }

      return '';
    });

    summaryGrid.innerHTML = cards.join('');

    const durationMs = rows.at(-1)._elapsedMs;
    fileInfo.innerHTML = [
      `<strong>${escapeHtml(file.name)}</strong>`,
      `${formatBytes(file.size)} · duração aproximada: ${formatDuration(durationMs)}`
    ].join('<br>');
  }

  function metricCard({ name, value, note, highlight = false, total = false }) {
    const classNames = ['metric-card'];
    if (highlight) classNames.push('highlight');
    if (total) classNames.push('total');

    return `<article class="${classNames.join(' ')}">
      <p class="metric-name">${escapeHtml(name)}</p>
      <p class="metric-value">${escapeHtml(value)}</p>
      <p class="metric-note">${escapeHtml(note)}</p>
    </article>`;
  }

  function getFinalCounterValue(data, key) {
    for (let index = data.length - 1; index >= 0; index -= 1) {
      const value = data[index][key];
      if (Number.isFinite(value)) return Math.max(0, value);
    }

    return null;
  }

  function getFinalPacketLossPercent(data) {
    for (let index = data.length - 1; index >= 0; index -= 1) {
      const { packetsLost, packetsReceived } = data[index];

      if (Number.isFinite(packetsLost) && Number.isFinite(packetsReceived)) {
        return calculatePacketLossPercent(packetsLost, packetsReceived);
      }
    }

    return null;
  }

  function getFinalResolution(data) {
    for (let index = data.length - 1; index >= 0; index -= 1) {
      const width = data[index].videoWidth;
      const height = data[index].videoHeight;
      if (Number.isFinite(width) && Number.isFinite(height)) {
        return `${Math.round(width)}x${Math.round(height)} px`;
      }
    }
    return null;
  }

  function average(values) {
    const valid = values.filter(Number.isFinite);
    return valid.length
      ? valid.reduce((sum, value) => sum + value, 0) / valid.length
      : null;
  }

  function renderTabs() {
    tabs.innerHTML = GROUPS.map((group) => (
      `<button class="tab" type="button" role="tab" data-group="${group.id}" aria-selected="false">${group.label}</button>`
    )).join('');

    tabs.querySelectorAll('.tab').forEach((button) => {
      button.addEventListener('click', () => {
        const group = GROUPS.find((item) => item.id === button.dataset.group);
        if (group) selectGroup(group);
      });
    });
  }

  function selectGroup(group) {
    currentGroup = group;
    chartTitle.textContent = group.title;

    tabs.querySelectorAll('.tab').forEach((button) => {
      const active = button.dataset.group === group.id;
      button.classList.toggle('active', active);
      button.setAttribute('aria-selected', String(active));
    });

    renderLegend(group);
    drawChart();
  }

  function renderLegend(group) {
    legend.innerHTML = group.keys.map((key, index) => (
      `<span class="legend-item">
        <span class="legend-swatch" style="background:${COLORS[index]}"></span>
        ${escapeHtml(METRICS[key].label)}
      </span>`
    )).join('');
  }

  function drawChart() {
    if (!rows.length) return;

    const rect = canvas.getBoundingClientRect();
    const dpr = window.devicePixelRatio || 1;

    canvas.width = Math.max(1, Math.floor(rect.width * dpr));
    canvas.height = Math.max(1, Math.floor(rect.height * dpr));
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

    const width = rect.width;
    const height = rect.height;
    const padding = { top: 20, right: 22, bottom: 48, left: 68 };
    const plot = {
      x: padding.left,
      y: padding.top,
      w: Math.max(1, width - padding.left - padding.right),
      h: Math.max(1, height - padding.top - padding.bottom)
    };

    ctx.clearRect(0, 0, width, height);

    const points = downsample(rows, Math.max(160, Math.floor(plot.w * 1.4)));
    const keys = currentGroup.keys;
    const allValues = points
      .flatMap((row) => keys.map((key) => row[key]))
      .filter(Number.isFinite);

    if (!allValues.length) {
      chartState = null;
      ctx.fillStyle = '#9db0c8';
      ctx.font = '14px system-ui';
      ctx.textAlign = 'center';
      ctx.fillText('Sem dados numéricos para este grupo.', width / 2, height / 2);
      return;
    }

    let minY = Math.min(...allValues);
    let maxY = Math.max(...allValues);

    if (minY === maxY) {
      minY -= 1;
      maxY += 1;
    }

    const yMargin = (maxY - minY) * 0.08;
    minY = Math.max(0, minY - yMargin);
    maxY += yMargin;

    const xValues = points.map((row) => row._elapsedMs);
    const minX = Math.min(...xValues);
    const maxX = Math.max(...xValues);

    const xScale = (value) => (
      plot.x + ((value - minX) / Math.max(1, maxX - minX)) * plot.w
    );

    const yScale = (value) => (
      plot.y + plot.h - ((value - minY) / Math.max(Number.EPSILON, maxY - minY)) * plot.h
    );

    drawGrid(plot, minX, maxX, minY, maxY, xScale, yScale);

    keys.forEach((key, seriesIndex) => {
      ctx.beginPath();
      ctx.strokeStyle = COLORS[seriesIndex];
      ctx.lineWidth = 2;

      let started = false;

      points.forEach((row) => {
        const value = row[key];
        if (!Number.isFinite(value)) {
          started = false;
          return;
        }

        const x = xScale(row._elapsedMs);
        const y = yScale(value);

        if (!started) {
          ctx.moveTo(x, y);
          started = true;
        } else {
          ctx.lineTo(x, y);
        }
      });

      ctx.stroke();
    });

    chartState = { points, keys, plot, minX, maxX };
  }

  function drawGrid(plot, minX, maxX, minY, maxY, xScale, yScale) {
    ctx.font = '12px system-ui';
    ctx.fillStyle = '#8398b4';
    ctx.strokeStyle = 'rgba(157, 176, 200, .16)';
    ctx.lineWidth = 1;

    const ticks = 5;

    for (let index = 0; index <= ticks; index += 1) {
      const ratio = index / ticks;
      const value = minY + (maxY - minY) * ratio;
      const y = yScale(value);

      ctx.beginPath();
      ctx.moveTo(plot.x, y);
      ctx.lineTo(plot.x + plot.w, y);
      ctx.stroke();

      ctx.textAlign = 'right';
      ctx.textBaseline = 'middle';
      ctx.fillText(compact(value), plot.x - 10, y);
    }

    for (let index = 0; index <= ticks; index += 1) {
      const ratio = index / ticks;
      const value = minX + (maxX - minX) * ratio;
      const x = xScale(value);

      ctx.beginPath();
      ctx.moveTo(x, plot.y);
      ctx.lineTo(x, plot.y + plot.h);
      ctx.stroke();

      ctx.textAlign = 'center';
      ctx.textBaseline = 'top';
      ctx.fillText(formatDuration(value), x, plot.y + plot.h + 12);
    }
  }

  function downsample(data, threshold) {
    if (data.length <= threshold) return data;

    const result = [];
    const step = (data.length - 1) / (threshold - 1);

    for (let index = 0; index < threshold; index += 1) {
      result.push(data[Math.round(index * step)]);
    }

    return result;
  }

  function handlePointer(event) {
    if (!chartState) return;

    const rect = canvas.getBoundingClientRect();
    const x = event.clientX - rect.left;
    const y = event.clientY - rect.top;
    const { plot, points, keys, minX, maxX } = chartState;

    if (x < plot.x || x > plot.x + plot.w || y < plot.y || y > plot.y + plot.h) {
      hideTooltip();
      return;
    }

    const targetX = minX + ((x - plot.x) / plot.w) * (maxX - minX);
    const row = points.reduce((best, item) => (
      Math.abs(item._elapsedMs - targetX) < Math.abs(best._elapsedMs - targetX)
        ? item
        : best
    ), points[0]);

    const lines = keys.map((key, index) => (
      `<div>
        <span style="color:${COLORS[index]}">●</span>
        ${escapeHtml(METRICS[key].label)}:
        <strong style="display:inline">${escapeHtml(formatValue(row[key], METRICS[key]))}</strong>
      </div>`
    )).join('');

    tooltip.innerHTML = `<strong>${escapeHtml(formatDuration(row._elapsedMs))}</strong>${lines}`;
    tooltip.classList.remove('hidden');

    const desiredLeft = x + 14;
    const tooltipWidth = 250;
    const left = desiredLeft + tooltipWidth > rect.width ? x - tooltipWidth : desiredLeft;

    tooltip.style.left = `${Math.max(4, left)}px`;
    tooltip.style.top = `${Math.max(4, y - 20)}px`;
  }

  function hideTooltip() {
    tooltip.classList.add('hidden');
  }

  canvas.addEventListener('mousemove', handlePointer);
  canvas.addEventListener('mouseleave', hideTooltip);
  window.addEventListener('resize', debounce(drawChart, 100));

  function formatValue(value, meta, decimals = meta.decimals) {
    if (!Number.isFinite(value)) return 'N/D';

    const formatted = new Intl.NumberFormat('pt-BR', {
      minimumFractionDigits: decimals,
      maximumFractionDigits: decimals
    }).format(value);

    return `${formatted}${meta.unit ? ` ${meta.unit}` : ''}`;
  }

  function compact(value) {
    if (Math.abs(value) >= 1_000_000) {
      return `${compactNumberFormat.format(value / 1_000_000)} mi`;
    }

    if (Math.abs(value) >= 1_000) {
      return `${compactNumberFormat.format(value / 1_000)} mil`;
    }

    return compactNumberFormat.format(value);
  }

  function formatDuration(ms) {
    if (!Number.isFinite(ms)) return 'N/D';
    if (ms < 1000) return `${Math.round(ms)} ms`;
    if (ms < 60_000) return `${(ms / 1000).toFixed(1).replace('.', ',')} s`;

    const minutes = Math.floor(ms / 60_000);
    const seconds = Math.round((ms % 60_000) / 1000);
    return `${minutes}m ${seconds}s`;
  }

  function formatBytes(bytes) {
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 ** 2) return `${(bytes / 1024).toFixed(1).replace('.', ',')} KB`;
    return `${(bytes / 1024 ** 2).toFixed(1).replace('.', ',')} MB`;
  }

  function setStatus(message, success = false) {
    status.textContent = message;
    status.classList.toggle('success', success);
  }

  function showError(message) {
    errorBox.textContent = message;
    errorBox.classList.remove('hidden');
  }

  function hideError() {
    errorBox.classList.add('hidden');
  }

  function escapeHtml(value) {
    return String(value).replace(/[&<>'"]/g, (char) => ({
      '&': '&amp;',
      '<': '&lt;',
      '>': '&gt;',
      "'": '&#39;',
      '"': '&quot;'
    })[char]);
  }

  function debounce(fn, delay) {
    let timer;
    return (...args) => {
      clearTimeout(timer);
      timer = setTimeout(() => fn(...args), delay);
    };
  }
})();
