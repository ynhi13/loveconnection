// dashboard-common.js

/* ==========================
   HELPER & COLORS (Match global.css)
========================== */
const COLORS = {
    primary: '#20B970',    // --primary-color
    warning: '#FF7B38',    // --warning-custom
    info: '#0dcaf0',       // Bootstrap info
    danger: '#dc3545',
    text: '#333333',
    grid: '#f0f0f0',
    bg_light_green: 'rgba(32, 185, 112, 0.15)',
    bg_light_orange: 'rgba(255, 123, 56, 0.15)'
};

/* ==========================
   1️. STACKED BAR CHART
   (NEW / PROCESSING / DONE theo 7 ngày)
========================== */
function renderStackedBar(ctxId, labels, dataNew, dataProcessing, dataDone) {
    const ctx = document.getElementById(ctxId);
    if (!ctx) return;

    new Chart(ctx, {
        type: 'bar',
        data: {
            labels: labels,
            datasets: [
                { label: 'Mới', data: dataNew, backgroundColor: COLORS.warning, borderRadius: 4 },
                { label: 'Đang xử lý', data: dataProcessing, backgroundColor: COLORS.info, borderRadius: 4 },
                { label: 'Hoàn thành', data: dataDone, backgroundColor: COLORS.primary, borderRadius: 4 }
            ]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            scales: {
                x: { stacked: true, grid: { display: false } }, 
                y: { stacked: true, beginAtZero: true, border: { dash: [4, 4] } }
            },
            plugins: {
                legend: { position: 'bottom', labels: { usePointStyle: true, padding: 20 } }
            }
        }
    });
}

/* ==========================
   2️. LINE CHART
   (Tổng request theo ngày)
========================== */
function renderLineChart(ctxId, labels, data) {
    const ctx = document.getElementById(ctxId);
    if (!ctx) return;

    // Tạo gradient
    let gradient = ctx.getContext('2d').createLinearGradient(0, 0, 0, 400);
    gradient.addColorStop(0, COLORS.bg_light_green);
    gradient.addColorStop(1, 'rgba(255, 255, 255, 0)');

    new Chart(ctx, {
        type: 'line',
        data: {
            labels: labels,
            datasets: [{
                label: 'Tổng yêu cầu',
                data: data,
                borderColor: COLORS.primary,
                backgroundColor: gradient,
                borderWidth: 2,
                pointBackgroundColor: '#fff',
                pointBorderColor: COLORS.primary,
                pointRadius: 4,
                pointHoverRadius: 6,
                fill: true,
                tension: 0.3
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: {
                y: { beginAtZero: true, ticks: { stepSize: 1 } },
                x: { grid: { display: false } }
            }
        }
    });
}

/* ==========================
   3️. DOUGHNUT CHART
   (Tỷ lệ trạng thái: New, Processing, Done)
========================== */
function renderStatusDoughnut(ctxId, cNew, cProcessing, cDone) {
    const ctx = document.getElementById(ctxId);
    if (!ctx) return;

    // Xử lý khi không có dữ liệu
    const total = cNew + cProcessing + cDone;
    const dataVal = total === 0 ? [1] : [cNew, cProcessing, cDone];
    const colorVal = total === 0 ? ['#e9ecef'] : [COLORS.warning, COLORS.info, COLORS.primary];

    new Chart(ctx, {
        type: 'doughnut',
        data: {
            labels: ['Mới', 'Đang xử lý', 'Đã xong'],
            datasets: [{
                data: dataVal,
                backgroundColor: colorVal,
                borderWidth: 0,
                cutout: '75%'
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { position: 'bottom', labels: { usePointStyle: true, padding: 20 } }
            }
        }
    });
}

/* ==========================
   4️. HEATMAP (Khung giờ bận rộn)
   (Yêu cầu: chartjs-chart-matrix)
========================== */
function renderHeatmap(ctxId, matrixData) {
    const ctx = document.getElementById(ctxId);
    if (!ctx) return;

    // matrixData dạng: [{x: '1', y: 'Mon', v: 10}, ...]
    // x: Giờ (0-23), y: Thứ (1-7 hoặc Sun-Sat)

    new Chart(ctx, {
        type: 'matrix',
        data: {
            datasets: [{
                label: 'Mật độ',
                data: matrixData,
                backgroundColor(c) {
                    const value = c.dataset.data[c.dataIndex].v;
                    // Alpha thay đổi theo độ lớn giá trị (đậm dần)
                    // Màu gốc là Primary Green (#20B970)
                    const alpha = value === 0 ? 0.05 : Math.min(0.2 + (value / 5), 1);
                    return `rgba(32, 185, 112, ${alpha})`;
                },
                borderColor: '#fff',
                borderWidth: 1,
                width: ({ chart }) => (chart.chartArea || {}).width / 24 - 1,
                height: ({ chart }) => (chart.chartArea || {}).height / 7 - 1
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: {
                legend: { display: false },
                tooltip: {
                    callbacks: {
                        title: () => '',
                        label: (context) => {
                            const v = context.raw;
                            return `${v.y}, ${v.x}h: ${v.v} yêu cầu`;
                        }
                    }
                }
            },
            scales: {
                x: {
                    type: 'linear',
                    position: 'top',
                    min: 0, max: 24,
                    ticks: { stepSize: 2, callback: v => `${v}h` },
                    grid: { display: false }
                },
                y: {
                    type: 'category',
                    labels: ['CN', 'T2', 'T3', 'T4', 'T5', 'T6', 'T7'],
                    grid: { display: false }
                }
            }
        }
    });
}

// Export global
window.DashboardCharts = {
    renderStackedBar,
    renderLineChart,
    renderStatusDoughnut,
    renderHeatmap
};