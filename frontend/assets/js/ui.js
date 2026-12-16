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
  assignment: { ACTIVE: ['Đang cư trú', 'green'], ENDED: ['Đã kết thúc', 'gray'] },
  equipment: { GOOD: ['Tốt', 'green'], BROKEN: ['Hỏng', 'red'], REPAIRING: ['Đang sửa', 'yellow'], LIQUIDATED: ['Đã thanh lý', 'gray'] },
  violation: { PENDING: ['Chưa xử lý', 'yellow'], RESOLVED: ['Đã xử lý', 'green'] }
};

const UI = {
  esc(v) {
    return String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  },
  money(n) { return Number(n || 0).toLocaleString('vi-VN') + '\u00a0₫'; },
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
    wrap.addEventListener('hidden.bs.modal', () => wrap.remove());
    if (onShown) wrap.addEventListener('shown.bs.modal', () => onShown(api));
    modal.show();
    return api;
  },

  field(label, input, col = 12, hint) {
    return `<div class="col-md-${col}"><label class="form-label small fw-semibold">${label}</label>${input}${hint ? `<div class="form-text">${hint}</div>` : ''}</div>`;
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
    return `<div class="card-x stat h-100"><div class="ico ${cls}"><i class="bi ${icon}"></i></div><div class="min-w-0"><div class="num ${numClass}">${value}</div><div class="lbl">${label}</div>${sub}</div></div>`;
  },

  debounce(fn, ms = 300) { let t; return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); }; }
};

/** Diện ưu tiên xét chỗ ở (khớp enum PriorityGroup ở backend, thứ tự ưu tiên giảm dần). */
const PRIORITY_GROUPS = [
  ['CHINH_SACH', 'Anh hùng LLVT/lao động, thương binh, bệnh binh, HSSV khuyết tật'],
  ['CON_NGUOI_CO_CONG', 'Con liệt sĩ, con thương binh, bệnh binh, con người có công'],
  ['VUNG_KHO_KHAN', 'Hộ khẩu vùng cao, vùng kinh tế – xã hội đặc biệt khó khăn'],
  ['DAN_TOC_THIEU_SO', 'Có cha hoặc mẹ là người dân tộc thiểu số'],
  ['MO_COI', 'Mồ côi cả cha và mẹ'],
  ['HO_NGHEO', 'Con hộ nghèo, cận nghèo'],
  ['DOI_XUNG_KICH', 'Thành viên Đội thanh niên xung kích KTX']
];
const priorityOptions = selected => '<option value="">Không thuộc diện ưu tiên</option>'
  + PRIORITY_GROUPS.map(([k, v], i) => `<option value="${k}" ${k === selected ? 'selected' : ''}>${i + 1}. ${UI.esc(v)}</option>`).join('');
const priorityBadge = (code, label) => code
  ? `<span class="badge text-bg-warning" title="${UI.esc(label || '')}"><i class="bi bi-star-fill me-1"></i>Ưu tiên ${PRIORITY_GROUPS.findIndex(p => p[0] === code) + 1}</span>` : '';

/**
 * Danh sách tải dần kiểu Paging/RecyclerView của Android:
 *  - lần đầu chỉ tải đủ số dòng vừa khung nhìn + `prefetch` dòng phía dưới;
 *  - khi cuộn gần cuối (còn cách `prefetch` dòng) tự tải ngầm `prefetch` dòng tiếp theo;
 *  - đang tải thì hiện các dòng khung xám (skeleton); đổi bộ lọc thì bỏ kết quả cũ đang về muộn.
 * Phạm vi tải là [start, start + max) để kết hợp được với phân trang (VD mỗi trang 100 dòng).
 *
 *   const list = InfiniteList.create({ scroller, tbody, cols, fetch: (offset, limit) => Promise<{items,total}>,
 *                                      row: item => '<tr>…</tr>', skeleton: () => '<tr>…</tr>', onLoad: info => {} });
 *   list.reset({ start: 0, max: 100 });
 */
const InfiniteList = {
  create({ scroller, tbody, cols, fetch, row, skeleton, onLoad, rowHeight = 57, prefetch = 20, emptyText, perRow = 1 }) {
    const st = { items: [], total: 0, start: 0, max: Infinity, loading: false, gen: 0, done: false, error: null };
    const isTable = tbody.tagName === 'TBODY';
    const sentinel = document.createElement(isTable ? 'tr' : 'div');
    sentinel.className = isTable ? 'il-sentinel' : 'col-12 il-sentinel';
    if (isTable) sentinel.innerHTML = `<td colspan="${cols}"></td>`;
    const emptyHtml = t => isTable ? UI.empty(cols, t) : `<div class="col-12 text-center text-muted py-4">${UI.esc(t || 'Không có dữ liệu phù hợp')}</div>`;
    const errorHtml = m => isTable ? UI.errorRow(cols, m) : `<div class="col-12"><div class="alert alert-danger">${UI.esc(m)}</div></div>`;
    // Lưới thẻ (perRow thẻ một hàng): rowHeight là chiều cao một hàng thẻ
    const skel = n => Array.from({ length: n }, () => (skeleton ? skeleton() : `<tr data-sk>${'<td><span class="sk"></span></td>'.repeat(cols)}</tr>`)).join('');
    const clearSkeleton = () => tbody.querySelectorAll('[data-sk]').forEach(r => r.remove());
    const visibleCount = () => Math.max(5, Math.ceil((scroller.clientHeight || 600) / rowHeight) * perRow);

    const nearBottom = () => {
      const s = sentinel.getBoundingClientRect(), r = scroller.getBoundingClientRect();
      return s.top < r.bottom + Math.ceil(prefetch / perRow) * rowHeight;
    };

    const load = async () => {
      if (st.loading || st.done) return;
      const gen = st.gen;
      const first = st.items.length === 0;
      const remaining = st.max - st.items.length;
      const limit = Math.min(remaining, first ? visibleCount() + prefetch : prefetch);
      if (limit <= 0) { st.done = true; return; }
      st.loading = true;
      sentinel.insertAdjacentHTML('beforebegin', skel(first ? visibleCount() : Math.min(limit, 4 * perRow)));
      try {
        const page = await fetch(st.start + st.items.length, limit);
        if (gen !== st.gen) return;                       // bộ lọc đã đổi trong lúc chờ
        clearSkeleton();
        st.total = page.total;
        st.items.push(...page.items);
        const html = page.items.map(row).join('');
        sentinel.insertAdjacentHTML('beforebegin', html);
        if (page.items.length < limit || st.items.length >= st.max || st.start + st.items.length >= st.total) st.done = true;
        if (st.items.length === 0) sentinel.insertAdjacentHTML('beforebegin', emptyHtml(emptyText));
        onLoad && onLoad({ ...st, page });
      } catch (e) {
        if (gen !== st.gen) return;
        clearSkeleton();
        st.error = e;
        st.done = true;
        sentinel.insertAdjacentHTML('beforebegin', errorHtml(e.message));
      } finally {
        if (gen === st.gen) st.loading = false;
      }
      // Nội dung còn ngắn hơn khung nhìn + vùng tải ngầm → tải tiếp ngay
      if (gen === st.gen && !st.done && nearBottom()) load();
    };

    const observer = new IntersectionObserver(es => { if (es.some(e => e.isIntersecting)) load(); },
      { root: scroller, rootMargin: `0px 0px ${Math.ceil(prefetch / perRow) * rowHeight}px 0px` });

    const api = {
      state: st,
      reset({ start = 0, max = Infinity } = {}) {
        st.gen++;
        Object.assign(st, { items: [], total: 0, start, max, loading: false, done: false, error: null });
        tbody.innerHTML = '';
        tbody.appendChild(sentinel);
        scroller.scrollTop = 0;
        observer.disconnect();
        observer.observe(sentinel);
        load();
      },
      /** Cập nhật một dòng tại chỗ (giữ nguyên vị trí cuộn). */
      replace(id, item) {
        const i = st.items.findIndex(x => x.id === id);
        if (i < 0) return;
        st.items[i] = item;
        const old = tbody.querySelector(`[data-row-id="${id}"]`);
        if (old) old.outerHTML = row(item);
      },
      remove(id) {
        st.items = st.items.filter(x => x.id !== id);
        st.total = Math.max(0, st.total - 1);
        tbody.querySelector(`[data-row-id="${id}"]`)?.remove();
      },
      find: id => st.items.find(x => x.id == id)
    };
    return api;
  }
};

/**
 * Bảng phân trang (mỗi trang `size` dòng) + tải dần trong trang bằng InfiniteList — dùng chung cho
 * tài khoản, sinh viên, phòng. fetch(offset, limit) → {items, total, summary}.
 */
const PagedList = {
  create({ scroller, body, pager, count, cols, size = 100, fetch, row, skeleton, onSummary, onLoad, rowHeight, perRow, unit = 'dòng', emptyText }) {
    const st = { page: 0, total: 0 };
    const pages = () => Math.max(1, Math.ceil(st.total / size));
    const renderPager = () => {
      const n = pages(), p = st.page;
      const item = (i, label = i + 1, disabled = false, active = false) =>
        `<li class="page-item ${disabled ? 'disabled' : ''} ${active ? 'active' : ''}"><a class="page-link" href="#" data-page="${i}">${label}</a></li>`;
      const set = [...new Set([0, n - 1, p - 2, p - 1, p, p + 1, p + 2].filter(i => i >= 0 && i < n))].sort((a, b) => a - b);
      let html = item(p - 1, '‹', p === 0), last = -1;
      set.forEach(i => {
        if (i - last > 1) html += '<li class="page-item disabled"><span class="page-link">…</span></li>';
        html += item(i, i + 1, false, i === p);
        last = i;
      });
      pager.innerHTML = html + item(p + 1, '›', p >= n - 1);
    };
    const renderCount = () => {
      const loaded = list.state.items.length;
      const from = st.total ? st.page * size + 1 : 0, to = Math.min(st.total, (st.page + 1) * size);
      const f = n => n.toLocaleString('vi-VN');
      count.innerHTML = st.total
        ? `Trang ${st.page + 1}/${pages()} · ${unit} ${f(from)}–${f(to)} trên tổng <b>${f(st.total)}</b>` + (loaded < to - from + 1 ? ` · đã tải ${loaded}, cuộn xuống để tải tiếp` : '')
        : `Không có ${unit} phù hợp`;
    };
    const list = InfiniteList.create({
      scroller, tbody: body, cols, row, skeleton, rowHeight, perRow, emptyText,
      fetch: async (offset, limit) => {
        const r = await fetch(offset, limit);
        st.total = r.total;
        onSummary && onSummary(r.summary || {});
        return r;
      },
      onLoad: info => { renderPager(); renderCount(); onLoad && onLoad(info); }
    });
    pager.addEventListener('click', e => {
      const a = e.target.closest('[data-page]');
      if (!a) return;
      e.preventDefault();
      const p = Number(a.dataset.page);
      if (p >= 0 && p < pages() && p !== st.page) api.open(p);
    });
    const api = {
      list, state: st,
      open(p) { st.page = Math.max(0, p); list.reset({ start: st.page * size, max: size }); },
      reload(keepPage = false) { api.open(keepPage ? st.page : 0); },
      replace: (id, item) => list.replace(id, item),
      find: id => list.find(id)
    };
    return api;
  }
};

Object.assign(UI, {
  /** Dòng khung xám mặc định cho bảng `cols` cột. */
  skeletonRow(cols) {
    const w = [55, 70, 80, 60, 45, 75, 65, 50, 40];
    return `<tr data-sk>${Array.from({ length: cols }, (_, i) => `<td><span class="sk" style="width:${w[i % w.length] + (Math.random() * 20 | 0)}%"></span>${i === 1 || i === 2 ? '<br><span class="sk mt-2" style="width:45%;height:9px"></span>' : ''}</td>`).join('')}</tr>`;
  },
  /** Nút lọc theo trạng thái (kèm số lượng) từ bảng nhãn LABELS[kind]; data-st = mã trạng thái, '' = tất cả. */
  statusTabs(kind, current, byStatus = {}, all = 0, extra = []) {
    const f = n => Number(n || 0).toLocaleString('vi-VN');
    const btn = (v, label, n) => `<button type="button" class="btn btn-sm ${current === v ? 'btn-primary' : 'btn-outline-primary'}" data-st="${v}">${UI.esc(label)} <span class="badge ${current === v ? 'text-bg-light' : 'text-bg-primary'} ms-1">${f(n)}</span></button>`;
    return btn('', 'Tất cả', all) + Object.entries(LABELS[kind] || {}).map(([k, [label]]) => btn(k, label, byStatus[k])).join('')
      + extra.map(([v, label, n]) => btn(v, label, n)).join('');
  },
  /** Ô tìm & chọn sinh viên (gõ mã / tên → gợi ý từ máy chủ), thay cho ô chọn chứa hàng nghìn sinh viên. */
  studentPicker(name = 'studentId', placeholder = 'Gõ mã SV hoặc họ tên để tìm...') {
    return `<div class="position-relative" data-student-picker>
      <input class="form-control" data-sp-input placeholder="${UI.esc(placeholder)}" autocomplete="off">
      <input type="hidden" name="${UI.esc(name)}" data-sp-value>
      <div class="list-group position-absolute w-100 shadow-sm d-none" data-sp-list style="z-index:1060;max-height:260px;overflow:auto"></div></div>`;
  },
  bindStudentPicker(scope, { residing } = {}) {
    scope.querySelectorAll('[data-student-picker]').forEach(box => {
      const input = box.querySelector('[data-sp-input]'), value = box.querySelector('[data-sp-value]'), list = box.querySelector('[data-sp-list]');
      let gen = 0;
      const search = UI.debounce(async () => {
        const q = input.value.trim(), my = ++gen;
        value.value = '';
        if (q.length < 2) { list.classList.add('d-none'); return; }
        list.innerHTML = '<div class="list-group-item small text-muted"><span class="sk" style="width:60%"></span></div>';
        list.classList.remove('d-none');
        try {
          const r = await Http.get('/api/students/page', { q, status: 'ACTIVE', residing, limit: 15 });
          if (my !== gen) return;
          list.innerHTML = r.items.map(s => `<button type="button" class="list-group-item list-group-item-action py-2" data-id="${s.id}" data-label="${UI.esc(s.studentCode + ' - ' + s.fullName)}">
              <b>${UI.esc(s.studentCode)}</b> ${UI.esc(s.fullName)}<span class="small text-muted">${s.roomCode ? ' · ' + UI.esc(s.roomCode) : ' · chưa có phòng'}${s.className ? ' · ' + UI.esc(s.className) : ''}</span></button>`).join('')
            || '<div class="list-group-item small text-muted">Không tìm thấy sinh viên</div>';
        } catch (e) { list.innerHTML = `<div class="list-group-item small text-danger">${UI.esc(e.message)}</div>`; }
      }, 250);
      input.addEventListener('input', search);
      list.addEventListener('click', e => {
        const b = e.target.closest('[data-id]');
        if (!b) return;
        value.value = b.dataset.id;
        input.value = b.dataset.label;
        list.classList.add('d-none');
        box.dispatchEvent(new CustomEvent('student-picked', { bubbles: true, detail: { id: Number(b.dataset.id) } }));
      });
      input.addEventListener('blur', () => setTimeout(() => list.classList.add('d-none'), 200));
    });
  }
});
