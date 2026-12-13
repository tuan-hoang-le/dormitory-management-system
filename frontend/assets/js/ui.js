const LABELS = {
  contract: { DRAFT: ['Bản nháp', 'yellow'], ACTIVE: ['Hiệu lực', 'green'], EXPIRED: ['Hết hạn', 'gray'], TERMINATED: ['Đã chấm dứt', 'red'], CANCELLED: ['Đã hủy', 'gray'] },
  invoice: { UNPAID: ['Chưa thanh toán', 'red'], PARTIALLY_PAID: ['Thanh toán một phần', 'yellow'], PAID: ['Đã thanh toán', 'green'], CANCELLED: ['Đã hủy', 'gray'] },
  request: { PENDING: ['Chờ tiếp nhận', 'yellow'], IN_PROGRESS: ['Đang xử lý', 'blue'], RESOLVED: ['Đã giải quyết', 'green'], REJECTED: ['Từ chối', 'red'], CANCELLED: ['Đã hủy', 'gray'] },
  category: { ELECTRICAL: ['Điện', 'yellow'], PLUMBING: ['Nước', 'blue'], EQUIPMENT: ['Thiết bị', 'gray'], FACILITY: ['Cơ sở vật chất', 'gray'], OTHER: ['Khác', 'gray'] },
  priority: { LOW: ['Thấp', 'gray'], MEDIUM: ['Trung bình', 'yellow'], HIGH: ['Cao', 'red'] },
  fee: { ROOM: ['Tiền phòng', 'blue'], ELECTRICITY: ['Tiền điện', 'yellow'], WATER: ['Tiền nước', 'blue'], OTHER: ['Phí khác', 'gray'] },
  method: { CASH: ['Tiền mặt', 'gray'], BANK_TRANSFER: ['Chuyển khoản', 'blue'] },
  room: { EMPTY: ['Trống', 'green'], OCCUPIED: ['Đang ở', 'blue'], MAINTENANCE: ['Bảo trì', 'yellow'], INACTIVE: ['Ngừng sử dụng', 'gray'] },
  utility: { ELECTRICITY: ['Điện', 'yellow'], WATER: ['Nước', 'blue'] },
  action: { CREATE: ['Tạo', 'gray'], UPDATE: ['Cập nhật', 'blue'], SIGN: ['Ký kết', 'blue'], ACTIVATE: ['Có hiệu lực', 'green'], EXTEND: ['Gia hạn', 'green'], TERMINATE: ['Chấm dứt', 'red'], CANCEL: ['Hủy', 'red'], EXPIRE: ['Hết hạn', 'gray'] },
  group: { RESIDING: ['Đang cư trú', 'blue'], UNASSIGNED: ['Chưa phân phòng', 'yellow'], ENDED: ['Đã kết thúc cư trú', 'gray'], INACTIVE: ['Ngừng hoạt động', 'gray'] },
  role: { ADMIN: ['Quản trị viên', 'red'], STAFF: ['Nhân viên', 'blue'], STUDENT: ['Sinh viên', 'green'] },
  accountStatus: { ACTIVE: ['Hoạt động', 'green'], LOCKED: ['Đã khóa', 'red'] },
  studentStatus: { ACTIVE: ['Hoạt động', 'green'], INACTIVE: ['Ngừng hoạt động', 'gray'] },
  registration: { PENDING: ['Chờ duyệt', 'yellow'], APPROVED: ['Đã duyệt', 'green'], REJECTED: ['Từ chối', 'red'], CANCELLED: ['Đã hủy', 'gray'] },
  assignment: { ACTIVE: ['Đang cư trú', 'green'], ENDED: ['Đã kết thúc', 'gray'] }
};

const UI = {
  esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  },
  money(n) { return Number(n || 0).toLocaleString('vi-VN') + ' ₫'; },
  num(n) { return Number(n || 0).toLocaleString('vi-VN'); },
  date(d) { if (!d) return '—'; const [y, m, day] = String(d).slice(0, 10).split('-'); return `${day}/${m}/${y}`; },
  datetime(d) { if (!d) return '—'; return `${UI.date(d)} ${String(d).slice(11, 16)}`; },
  period(p) { if (!p) return '—'; const [y, m] = p.split('-'); return `${m}/${y}`; },
  today() { const d = new Date(); return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10); },
  currentPeriod() { return UI.today().slice(0, 7); },
  label(kind, value) { return (LABELS[kind] && LABELS[kind][value] || [value ?? '—'])[0]; },
  badge(kind, value) {
    if (!value) return '<span class="text-muted">—</span>';
    const [text, color] = (LABELS[kind] && LABELS[kind][value]) || [value, 'gray'];
    return `<span class="badge-s b-${color}">${UI.esc(text)}</span>`;
  },
  options(kind, selected, withAll) {
    const all = withAll ? `<option value="">${withAll}</option>` : '';
    return all + Object.entries(LABELS[kind]).map(([v, [t]]) => `<option value="${v}" ${v === selected ? 'selected' : ''}>${t}</option>`).join('');
  },
  empty(cols, text) { return `<tr><td colspan="${cols}" class="text-center text-muted py-4">${text || 'Không có dữ liệu phù hợp'}</td></tr>`; },
  loading(cols) { return `<tr><td colspan="${cols}" class="text-center text-muted py-4"><span class="spinner-border spinner-border-sm me-2"></span>Đang tải...</td></tr>`; },
  errorRow(cols, msg) { return `<tr><td colspan="${cols}" class="text-center text-danger py-4">${UI.esc(msg)}</td></tr>`; },

  toast(message, type = 'success') {
    let box = document.getElementById('toastBox');
    if (!box) {
      box = document.createElement('div');
      box.id = 'toastBox';
      box.className = 'toast-container position-fixed top-0 end-0 p-3';
      box.style.zIndex = 2000;
      document.body.appendChild(box);
    }
    const el = document.createElement('div');
    el.className = `toast align-items-center text-bg-${type === 'error' ? 'danger' : type} border-0`;
    el.innerHTML = `<div class="d-flex"><div class="toast-body">${UI.esc(message)}</div><button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button></div>`;
    box.appendChild(el);
    const t = new bootstrap.Toast(el, { delay: 3500 });
    el.addEventListener('hidden.bs.toast', () => el.remove());
    t.show();
  },

  modal({ title, body, submitText = 'Lưu', submitClass = 'btn-primary', size = '', onSubmit, onShown, hideFooter }) {
    const wrap = document.createElement('div');
    wrap.className = 'modal fade';
    wrap.tabIndex = -1;
    wrap.innerHTML = `
      <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable ${size}">
        <form class="modal-content" novalidate>
          <div class="modal-header"><h5 class="modal-title">${UI.esc(title)}</h5><button type="button" class="btn-close" data-bs-dismiss="modal"></button></div>
          <div class="modal-body"><div class="alert alert-danger py-2 d-none" data-err></div>${body}</div>
          ${hideFooter ? '' : `<div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Đóng</button>
            ${onSubmit ? `<button class="btn ${submitClass}" data-submit>${UI.esc(submitText)}</button>` : ''}</div>`}
        </form>
      </div>`;
    document.body.appendChild(wrap);
    const modal = new bootstrap.Modal(wrap);
    const form = wrap.querySelector('form');
    const api = {
      el: wrap, form, close: () => modal.hide(),
      error(msg) { const err = wrap.querySelector('[data-err]'); err.textContent = msg; err.classList.toggle('d-none', !msg); },
      setBody(html) { wrap.querySelector('.modal-body').innerHTML = `<div class="alert alert-danger py-2 d-none" data-err></div>${html}`; }
    };
    form.onsubmit = async e => {
      e.preventDefault();
      if (!onSubmit) return;
      if (!form.checkValidity()) { form.classList.add('was-validated'); return; }
      const btn = wrap.querySelector('[data-submit]');
      btn.disabled = true;
      api.error('');
      try {
        const data = Object.fromEntries(new FormData(form).entries());
        const keep = await onSubmit(data, api);
        if (keep !== true) modal.hide();
      } catch (ex) {
        api.error(ex.message);
      } finally {
        btn.disabled = false;
      }
    };
    wrap.addEventListener('hide.bs.modal', () => {
      if (wrap.contains(document.activeElement)) document.activeElement.blur();
    });
    wrap.addEventListener('hidden.bs.modal', () => wrap.remove());
    if (onShown) wrap.addEventListener('shown.bs.modal', () => onShown(api));
    modal.show();
    return api;
  },

  _fid: 0,
  field(label, input, col = 12, hint) {
    const idMatch = input.match(/\bid="([^"]+)"/);
    let id = idMatch ? idMatch[1] : null;
    let html = input;
    if (!id) {
      id = `ui_fld_${++UI._fid}`;
      html = input.replace(/<(input|select|textarea)\b/i, `<$1 id="${id}"`);
    }
    return `<div class="col-md-${col}"><label class="form-label small fw-semibold" for="${id}">${label}</label>${html}${hint ? `<div class="form-text">${hint}</div>` : ''}</div>`;
  },

  csv(filename, headers, rows) {
    const cell = v => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const content = '﻿' + [headers.map(cell).join(','), ...rows.map(r => r.map(cell).join(','))].join('\r\n');
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([content], { type: 'text/csv;charset=utf-8' }));
    a.download = filename;
    a.click();
    URL.revokeObjectURL(a.href);
  },

  /** numClass: class CSS cho con số (vd 'fs-5'); sub: dòng phụ (HTML) dưới nhãn. */
  stat(icon, cls, value, label, numClass = '', sub = '') {
    return `<div class="card-x stat h-100"><div class="ico ${cls}"><i class="bi ${icon}"></i></div><div><div class="num ${numClass}">${value}</div><div class="lbl">${label}</div>${sub}</div></div>`;
  },

  debounce(fn, ms = 300) { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; }
};
