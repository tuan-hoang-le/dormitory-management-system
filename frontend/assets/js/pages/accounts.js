(() => {
  const user = Layout.mount('accounts', 'Tài khoản & phân quyền');
  if (!user) return;
  const root = document.getElementById('content');
  if (user.role !== 'admin') {
    root.innerHTML = '<div class="alert alert-danger">Chỉ Quản trị viên (ADMIN) mới có quyền quản lý tài khoản và phân quyền.</div>';
    return;
  }

  const PAGE_SIZE = 100;   // mỗi trang 100 tài khoản; trong trang tải dần theo cuộn
  const COLS = 9;
  const state = { q: '', role: '', status: '', sort: 'id', page: 0, total: 0, scope: {}, selected: new Set(), allMatching: false };
  const filterParams = () => ({ q: state.q, role: state.role, status: state.status });

  root.innerHTML = `
    <div class="card-x">
      <div class="d-flex flex-wrap gap-2 mb-3" id="roleTabs"></div>
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2 align-items-center">
          <div class="input-group" style="max-width:320px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" placeholder="Tên đăng nhập, họ tên, mã SV, SĐT..." autocomplete="off">
            <button class="btn btn-outline-secondary d-none" id="fQClear" title="Xóa tìm kiếm"><i class="bi bi-x-lg"></i></button>
          </div>
          <select id="fStatus" class="form-select" style="width:auto"></select>
          <select id="fSort" class="form-select" style="width:auto">
            <option value="id">Cũ nhất trước</option><option value="newest">Mới tạo trước</option>
            <option value="username">Tên đăng nhập A→Z</option><option value="fullName">Họ tên A→Z</option>
            <option value="lastLogin">Đăng nhập gần đây</option>
          </select>
        </div>
        <div class="d-flex gap-2">
          <button class="btn btn-outline-secondary" id="btnExport"><i class="bi bi-download me-1"></i>Xuất CSV</button>
          <button class="btn btn-primary" id="btnAdd"><i class="bi bi-plus-lg me-1"></i>Thêm tài khoản</button>
        </div>
      </div>
      <div id="bulkBar" class="alert alert-primary py-2 d-none d-flex flex-wrap align-items-center gap-2"></div>
      <div class="table-responsive il-scroll" id="scroller"><table class="table table-x">
        <thead><tr>
          <th style="width:36px"><input type="checkbox" class="form-check-input" id="chkAll" title="Chọn các dòng đã tải"></th>
          <th>Tên đăng nhập</th><th>Họ tên</th><th>Mật khẩu</th><th>Vai trò</th><th>Trạng thái</th><th>Sinh viên liên kết</th><th>Đăng nhập gần nhất</th><th class="text-end">Thao tác</th>
        </tr></thead>
        <tbody id="tbody"></tbody></table></div>
      <div class="d-flex flex-wrap justify-content-between align-items-center mt-3 gap-2">
        <div class="text-muted small" id="count"></div>
        <nav><ul class="pagination pagination-sm mb-0" id="pager"></ul></nav>
      </div>
    </div>`;

  const $ = s => root.querySelector(s);
  const tbody = $('#tbody');

  // ---------- Dòng ----------
  const skeletonRow = () => `<tr data-sk>
      <td><span class="sk sk-circle"></span></td>
      <td><span class="sk" style="width:${60 + Math.random() * 30 | 0}%"></span></td>
      <td><span class="sk" style="width:${55 + Math.random() * 35 | 0}%"></span></td>
      <td><span class="sk" style="width:70px"></span></td>
      <td><span class="sk sk-pill"></span></td><td><span class="sk sk-pill"></span></td>
      <td><span class="sk" style="width:60%"></span></td><td><span class="sk" style="width:80%"></span></td>
      <td class="text-end"><span class="sk" style="width:110px"></span></td></tr>`;

  const actions = a => {
    const b = (act, icon, title, cls = 'text-primary') =>
      `<button class="btn btn-sm btn-light" data-act="${act}" data-id="${a.id}" title="${title}"><i class="bi ${icon} ${cls}"></i></button>`;
    const isSelf = a.id === user.id;
    let html = b('edit', 'bi-pencil-square', 'Chỉnh sửa');
    if (!isSelf) html += b('reset', 'bi-key', 'Đặt lại mật khẩu', 'text-warning');
    if (a.role === 'STAFF') html += b('buildings', 'bi-geo-alt', 'Giao khu phụ trách', 'text-success');
    if (!isSelf) {
      html += a.status === 'ACTIVE'
        ? b('lock', 'bi-lock', 'Khóa tài khoản', 'text-warning')
        : b('unlock', 'bi-unlock', 'Mở khóa tài khoản', 'text-success');
      html += b('delete', 'bi-trash', 'Xóa / khóa tài khoản', 'text-danger');
    }
    return html;
  };

  const rowHtml = a => `<tr data-row-id="${a.id}" class="il-row-enter">
      <td><input type="checkbox" class="form-check-input" data-sel="${a.id}" ${state.allMatching || state.selected.has(a.id) ? 'checked' : ''} ${a.id === user.id ? 'disabled' : ''}></td>
      <td class="fw-semibold">${UI.esc(a.username)}${a.id === user.id ? ' <span class="badge text-bg-light">Bạn</span>' : ''}</td>
      <td>${UI.esc(a.fullName)}${a.phoneNumber ? `<div class="small text-muted">${UI.esc(a.phoneNumber)}</div>` : ''}</td>
      <td class="text-nowrap"><span class="pw-mask" title="Mật khẩu được lưu dạng băm BCrypt, không ai xem được, kể cả quản trị viên">••••••••</span>
        <div class="small text-muted"><i class="bi bi-shield-lock"></i> Đã mã hóa</div></td>
      <td>${UI.badge('role', a.role)}${a.role === 'STAFF' ? `<div class="small text-muted">${state.scope[a.id] ? 'Tòa ' + UI.esc(state.scope[a.id].join(', ')) : 'Tất cả các tòa'}</div>` : ''}${a.position ? `<div class="small text-muted">${UI.esc(a.position)}</div>` : ''}</td>
      <td>${UI.badge('accountStatus', a.status)}</td>
      <td>${a.studentCode ? `${UI.esc(a.studentName)} <span class="text-muted small">(${UI.esc(a.studentCode)})</span>` : '<span class="text-muted">—</span>'}</td>
      <td class="text-nowrap small text-muted">${UI.datetime(a.lastLoginAt)}</td>
      <td class="text-end text-nowrap">${actions(a)}</td></tr>`;

  // ---------- Bộ lọc có đếm số ----------
  const renderFilters = (byRole = {}, byStatus = {}) => {
    const sum = o => Object.values(o).reduce((x, y) => x + y, 0);
    const tab = (v, label) => {
      const n = v ? (byRole[v] || 0) : sum(byRole);
      return `<button class="btn btn-sm ${state.role === v ? 'btn-primary' : 'btn-outline-primary'}" data-role="${v}">${label} <span class="badge ${state.role === v ? 'text-bg-light' : 'text-bg-primary'} ms-1">${n.toLocaleString('vi-VN')}</span></button>`;
    };
    $('#roleTabs').innerHTML = tab('', 'Tất cả') + tab('STUDENT', 'Sinh viên') + tab('STAFF', 'Nhân viên') + tab('ADMIN', 'Quản trị viên');
    const opt = (v, label) => `<option value="${v}" ${state.status === v ? 'selected' : ''}>${label}${v ? ` (${(byStatus[v] || 0).toLocaleString('vi-VN')})` : ''}</option>`;
    $('#fStatus').innerHTML = opt('', 'Tất cả trạng thái') + opt('ACTIVE', 'Hoạt động') + opt('LOCKED', 'Đã khóa');
  };

  // ---------- Phân trang ----------
  const pageCount = () => Math.max(1, Math.ceil(state.total / PAGE_SIZE));
  const renderPager = () => {
    const n = pageCount(), p = state.page;
    const item = (i, label = i + 1, disabled = false, active = false) =>
      `<li class="page-item ${disabled ? 'disabled' : ''} ${active ? 'active' : ''}"><a class="page-link" href="#" data-page="${i}">${label}</a></li>`;
    const pages = new Set([0, n - 1, p - 2, p - 1, p, p + 1, p + 2].filter(i => i >= 0 && i < n));
    let html = item(p - 1, '‹', p === 0), last = -1;
    [...pages].sort((a, b) => a - b).forEach(i => {
      if (i - last > 1) html += '<li class="page-item disabled"><span class="page-link">…</span></li>';
      html += item(i, i + 1, false, i === p);
      last = i;
    });
    $('#pager').innerHTML = html + item(p + 1, '›', p >= n - 1);
  };

  const renderCount = () => {
    const loaded = list.state.items.length;
    const from = state.total ? state.page * PAGE_SIZE + 1 : 0;
    const to = Math.min(state.total, (state.page + 1) * PAGE_SIZE);
    $('#count').innerHTML = state.total
      ? `Trang ${state.page + 1}/${pageCount()} · tài khoản ${from.toLocaleString('vi-VN')}–${to.toLocaleString('vi-VN')} trên tổng <b>${state.total.toLocaleString('vi-VN')}</b>`
        + (loaded < to - from + 1 ? ` · đã tải ${loaded}, cuộn xuống để tải tiếp` : '')
      : 'Không có tài khoản phù hợp';
  };

  const list = InfiniteList.create({
    scroller: $('#scroller'), tbody, cols: COLS, prefetch: 20, rowHeight: 62,
    emptyText: 'Không có tài khoản phù hợp',
    skeleton: skeletonRow,
    row: rowHtml,
    fetch: async (offset, limit) => {
      const r = await Http.get('/api/accounts/page', { ...filterParams(), sort: state.sort, offset, limit });
      state.total = r.total;
      renderFilters(r.byRole, r.byStatus);
      return r;
    },
    onLoad: () => { renderPager(); renderCount(); syncChkAll(); }
  });

  const openPage = p => {
    state.page = Math.max(0, p);
    list.reset({ start: state.page * PAGE_SIZE, max: PAGE_SIZE });
  };
  const reload = (keepPage = false) => {
    if (!keepPage) { state.page = 0; clearSelection(); }
    openPage(state.page);
  };

  // ---------- Chọn nhiều + thao tác hàng loạt ----------
  const selectedCount = () => state.allMatching ? state.total : state.selected.size;
  const clearSelection = () => { state.selected.clear(); state.allMatching = false; renderBulk(); };
  const syncChkAll = () => {
    const ids = list.state.items.filter(a => a.id !== user.id).map(a => a.id);
    $('#chkAll').checked = state.allMatching || (ids.length > 0 && ids.every(id => state.selected.has(id)));
  };
  const renderBulk = () => {
    const bar = $('#bulkBar');
    const n = selectedCount();
    bar.classList.toggle('d-none', n === 0);
    if (!n) return;
    bar.innerHTML = `<b>Đã chọn ${n.toLocaleString('vi-VN')} tài khoản</b>
      ${!state.allMatching && state.total > state.selected.size ? `<button class="btn btn-link btn-sm p-0" data-bulk="all">Chọn tất cả ${state.total.toLocaleString('vi-VN')} kết quả đang lọc</button>` : ''}
      <span class="ms-auto d-flex flex-wrap gap-2">
        <button class="btn btn-sm btn-warning" data-bulk="LOCK"><i class="bi bi-lock me-1"></i>Khóa</button>
        <button class="btn btn-sm btn-success" data-bulk="UNLOCK"><i class="bi bi-unlock me-1"></i>Mở khóa</button>
        <button class="btn btn-sm btn-outline-dark" data-bulk="RESET_PASSWORD"><i class="bi bi-key me-1"></i>Đặt lại mật khẩu</button>
        <button class="btn btn-sm btn-light" data-bulk="clear">Bỏ chọn</button>
      </span>`;
  };

  $('#chkAll').onchange = e => {
    state.allMatching = false;
    list.state.items.filter(a => a.id !== user.id).forEach(a => e.target.checked ? state.selected.add(a.id) : state.selected.delete(a.id));
    tbody.querySelectorAll('[data-sel]:not(:disabled)').forEach(c => { c.checked = e.target.checked; });
    renderBulk();
  };

  $('#bulkBar').onclick = e => {
    const b = e.target.closest('[data-bulk]');
    if (!b) return;
    const act = b.dataset.bulk;
    if (act === 'clear') { clearSelection(); tbody.querySelectorAll('[data-sel]').forEach(c => { c.checked = false; }); syncChkAll(); return; }
    if (act === 'all') { state.allMatching = true; tbody.querySelectorAll('[data-sel]:not(:disabled)').forEach(c => { c.checked = true; }); syncChkAll(); renderBulk(); return; }
    openBulk(act);
  };

  const ACT_LABEL = { LOCK: 'Khóa', UNLOCK: 'Mở khóa', RESET_PASSWORD: 'Đặt lại mật khẩu' };
  const openBulk = action => {
    const n = selectedCount();
    UI.modal({
      title: `${ACT_LABEL[action]} ${n.toLocaleString('vi-VN')} tài khoản`, submitText: 'Thực hiện',
      submitClass: action === 'UNLOCK' ? 'btn-success' : 'btn-warning',
      body: action === 'RESET_PASSWORD'
        ? `<p>Hệ thống sinh <b>mật khẩu tạm ngẫu nhiên</b> (10 ký tự, có chữ và số) cho từng tài khoản và đăng xuất họ khỏi mọi phiên đang mở.</p>
           <div class="alert alert-warning py-2 small mb-0"><i class="bi bi-exclamation-triangle me-1"></i>Danh sách mật khẩu mới <b>chỉ hiện một lần</b> ngay sau bước này. Hãy tải file CSV để gửi cho từng người.</div>`
        : `<p class="mb-0">${action === 'LOCK' ? 'Tài khoản bị khóa sẽ bị đăng xuất ngay và không đăng nhập được nữa.' : 'Các tài khoản sẽ đăng nhập lại được.'} Tài khoản của chính bạn luôn được bỏ qua.</p>`,
      onSubmit: async (d, m) => {
        m.setBody('<div class="text-center py-4"><span class="spinner-border"></span><div class="small text-muted mt-2">Đang xử lý…</div></div>');
        const body = state.allMatching
          ? { action, allMatching: true, ...filterParams(), role: state.role || null, status: state.status || null }
          : { action, ids: [...state.selected] };
        const r = await Http.post('/api/accounts/bulk', body);
        UI.toast(`${ACT_LABEL[action]}: ${r.affected.toLocaleString('vi-VN')} tài khoản${r.skipped.length ? `, bỏ qua ${r.skipped.length}` : ''}`);
        clearSelection();
        reload(true);
        if (r.credentials.length) showCredentials(r.credentials);
      }
    });
  };

  // ---------- Mật khẩu: chỉ đặt lại, không xem được ----------
  const downloadCsv = (rows, filename) => {
    const esc = v => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const csv = '﻿' + rows.map(r => r.map(esc).join(',')).join('\n');
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  };

  const showCredentials = creds => {
    const m = UI.modal({
      title: creds.length === 1 ? `Mật khẩu mới của ${creds[0].username}` : `Mật khẩu mới của ${creds.length.toLocaleString('vi-VN')} tài khoản`,
      size: creds.length > 1 ? 'modal-lg' : '',
      body: `<div class="alert alert-warning py-2 small"><i class="bi bi-eye-slash me-1"></i>Mật khẩu chỉ hiện <b>một lần</b>; hệ thống chỉ lưu bản mã hóa. Đóng hộp thoại là không xem lại được.</div>
        ${creds.length === 1
          ? `<div class="input-group"><input class="form-control font-monospace fs-5" value="${UI.esc(creds[0].password)}" readonly id="pwOne">
             <button type="button" class="btn btn-outline-primary" id="pwCopy"><i class="bi bi-clipboard me-1"></i>Sao chép</button></div>`
          : `<div class="d-flex gap-2 mb-2"><button type="button" class="btn btn-sm btn-primary" id="pwCsv"><i class="bi bi-download me-1"></i>Tải file CSV</button>
             <button type="button" class="btn btn-sm btn-outline-primary" id="pwCopy"><i class="bi bi-clipboard me-1"></i>Sao chép tất cả</button></div>
             <div style="max-height:50vh;overflow:auto"><table class="table table-sm"><thead><tr><th>Tên đăng nhập</th><th>Họ tên</th><th>Mật khẩu mới</th></tr></thead>
             <tbody>${creds.slice(0, 300).map(c => `<tr><td>${UI.esc(c.username)}</td><td>${UI.esc(c.fullName)}</td><td class="font-monospace">${UI.esc(c.password)}</td></tr>`).join('')}</tbody></table>
             ${creds.length > 300 ? `<div class="small text-muted">Hiển thị 300 dòng đầu, tải file CSV để xem đủ ${creds.length.toLocaleString('vi-VN')} dòng.</div>` : ''}</div>`}`
    });
    const text = creds.map(c => `${c.username}\t${c.password}`).join('\n');
    m.el.querySelector('#pwCopy').onclick = async () => {
      try { await navigator.clipboard.writeText(creds.length === 1 ? creds[0].password : text); UI.toast('Đã sao chép'); }
      catch (e) { UI.toast('Trình duyệt chặn sao chép, hãy tự chọn và sao chép', 'error'); }
    };
    const csvBtn = m.el.querySelector('#pwCsv');
    if (csvBtn) csvBtn.onclick = () => downloadCsv([['Tên đăng nhập', 'Họ tên', 'Mật khẩu mới'], ...creds.map(c => [c.username, c.fullName, c.password])],
      `mat-khau-moi-${new Date().toISOString().slice(0, 10)}.csv`);
  };

  const openReset = a => UI.modal({
    title: `Đặt lại mật khẩu – ${a.username}`, submitText: 'Đặt lại', submitClass: 'btn-warning',
    body: `<p class="small text-muted">Mật khẩu được lưu dạng mã hóa một chiều (BCrypt) nên không ai xem được mật khẩu hiện tại, kể cả quản trị viên.
        Đặt lại sẽ đăng xuất <b>${UI.esc(a.fullName)}</b> khỏi mọi phiên đang mở.</p>
      ${UI.field('Mật khẩu mới', '<input name="password" class="form-control font-monospace" minlength="8" maxlength="100" pattern="(?=.*[A-Za-z])(?=.*\\d).+" placeholder="Để trống = hệ thống tự sinh mật khẩu ngẫu nhiên">', 12, 'Ít nhất 8 ký tự, có cả chữ và số')}`,
    onSubmit: async d => {
      const c = await Http.post(`/api/accounts/${a.id}/reset-password`, { password: d.password || null });
      showCredentials([c]);
    }
  });

  // ---------- Thêm / sửa / khóa / xóa / giao khu ----------
  const refreshRow = async id => {
    try { list.replace(id, await Http.get(`/api/accounts/${id}`)); } catch (e) { reload(true); }
  };

  const studentSelectHtml = (students, currentId) => `
    <select name="studentId" class="form-select">
      <option value="">-- Không liên kết --</option>
      ${students.map(s => `<option value="${s.id}" ${s.id == currentId ? 'selected' : ''}>${UI.esc(s.studentCode)} - ${UI.esc(s.fullName)}</option>`).join('')}
    </select>`;

  const openCreate = async () => {
    let students = [];
    try { students = (await Http.get('/api/students')).filter(s => !s.accountId); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Thêm tài khoản mới', submitText: 'Tạo tài khoản',
      body: `<div class="row g-3">
        ${UI.field('Tên đăng nhập', '<input name="username" class="form-control" minlength="3" maxlength="50" required>', 6)}
        ${UI.field('Mật khẩu', '<input name="password" type="password" class="form-control" minlength="6" maxlength="100" required>', 6)}
        ${UI.field('Họ tên', '<input name="fullName" class="form-control" maxlength="100" required>', 6)}
        ${UI.field('Vai trò', `<select name="role" class="form-select" required>${UI.options('role', 'STAFF')}</select>`, 6)}
        ${UI.field('Liên kết hồ sơ sinh viên (chỉ cho vai trò STUDENT)', studentSelectHtml(students, null), 12)}
      </div>`,
      onSubmit: async d => {
        await Http.post('/api/accounts', {
          username: d.username.trim(), password: d.password, fullName: d.fullName.trim(),
          role: d.role, studentId: d.studentId ? Number(d.studentId) : null
        });
        UI.toast('Đã tạo tài khoản thành công');
        reload(true);
      }
    });
  };

  const openEdit = async a => {
    let students = [];
    try { students = (await Http.get('/api/students')).filter(s => !s.accountId || s.accountId === a.id); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    const isSelf = a.id === user.id;
    UI.modal({
      title: `Cập nhật tài khoản ${a.username}`,
      body: `<div class="row g-3">
        ${UI.field('Họ tên', `<input name="fullName" class="form-control" maxlength="100" value="${UI.esc(a.fullName)}" required>`, 12)}
        ${UI.field('Vai trò', `<select name="role" class="form-select" ${isSelf ? 'disabled' : ''}>${UI.options('role', a.role)}</select>`, 6)}
        ${UI.field('Trạng thái', `<select name="status" class="form-select" ${isSelf ? 'disabled' : ''}>${UI.options('accountStatus', a.status)}</select>`, 6)}
        ${UI.field('Số điện thoại', `<input name="phoneNumber" class="form-control" maxlength="20" value="${UI.esc(a.phoneNumber || '')}">`, 6)}
        ${UI.field('Chức vụ', `<input name="position" class="form-control" maxlength="100" value="${UI.esc(a.position || '')}">`, 6)}
        ${UI.field('Sinh viên liên kết (chỉ cho STUDENT)', studentSelectHtml(students, a.studentId), 12)}
        <div class="col-12 small text-muted"><i class="bi bi-key me-1"></i>Đổi mật khẩu: dùng nút <b>Đặt lại mật khẩu</b> ở danh sách.</div>
      </div>`,
      onSubmit: async d => {
        await Http.put(`/api/accounts/${a.id}`, {
          fullName: d.fullName.trim(),
          role: isSelf ? a.role : d.role,
          status: isSelf ? a.status : d.status,
          newPassword: null,
          studentId: d.studentId ? Number(d.studentId) : null,
          phoneNumber: d.phoneNumber || null, position: d.position || null
        });
        UI.toast('Đã cập nhật tài khoản');
        refreshRow(a.id);
      }
    });
  };

  const toggleStatus = async (a, status) => {
    try {
      list.replace(a.id, await Http.post(`/api/accounts/${a.id}/status`, { status }));
      UI.toast(status === 'LOCKED' ? `Đã khóa và đăng xuất ${a.username}` : `Đã mở khóa tài khoản ${a.username}`);
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  const confirmDelete = a => UI.modal({
    title: `Xóa tài khoản ${a.username}`, submitText: 'Xác nhận', submitClass: 'btn-danger',
    body: `<p class="mb-0">Bạn chắc chắn muốn xóa tài khoản <b>${UI.esc(a.username)}</b>? Nếu tài khoản đã có dữ liệu nghiệp vụ, hệ thống sẽ chuyển sang trạng thái khóa (LOCKED).</p>`,
    onSubmit: async () => {
      const r = await Http.del(`/api/accounts/${a.id}`);
      UI.toast(r.message);
      if (r.deleted) { list.remove(a.id); state.total--; renderCount(); } else refreshRow(a.id);
    }
  });

  const openBuildings = async a => {
    let all = [];
    try { all = await Http.get('/api/accounts/buildings'); } catch (e) { UI.toast(e.message, 'error'); return; }
    const mine = state.scope[a.id] || [];
    UI.modal({
      title: `Khu phụ trách của ${a.fullName}`, submitText: 'Lưu',
      body: `<p class="small text-muted">Nhân viên chỉ thấy và thao tác phòng, phân phòng, hợp đồng, hóa đơn, điện nước, sự cố thuộc các tòa được chọn.
        Không chọn tòa nào = phụ trách <b>tất cả các tòa</b>.</p>
        <div class="d-flex flex-wrap gap-3">${all.map(b => `<div class="form-check">
          <input class="form-check-input" type="checkbox" name="b_${UI.esc(b)}" id="b_${UI.esc(b)}" ${mine.includes(b) ? 'checked' : ''}>
          <label class="form-check-label fw-semibold" for="b_${UI.esc(b)}">Tòa ${UI.esc(b)}</label></div>`).join('')}</div>`,
      onSubmit: async d => {
        const buildings = Object.keys(d).filter(k => k.startsWith('b_')).map(k => k.slice(2));
        const after = await Http.put(`/api/accounts/${a.id}/buildings`, { buildings });
        if (after && after.length) state.scope[a.id] = after; else delete state.scope[a.id];
        UI.toast('Đã cập nhật khu phụ trách');
        refreshRow(a.id);
      }
    });
  };

  const exportCsv = async () => {
    const qs = Object.entries(filterParams()).filter(([, v]) => v).map(([k, v]) => `${k}=${encodeURIComponent(v)}`).join('&');
    try {
      const res = await fetch(`/api/accounts/export${qs ? '?' + qs : ''}`, { credentials: 'same-origin', headers: Http.headers(false) });
      if (!res.ok) throw new Error(`Lỗi ${res.status}`);
      const a = document.createElement('a');
      a.href = URL.createObjectURL(await res.blob());
      a.download = `tai-khoan-${new Date().toISOString().slice(0, 10)}.csv`;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  // ---------- Sự kiện ----------
  tbody.addEventListener('change', e => {
    const c = e.target.closest('[data-sel]');
    if (!c) return;
    const id = Number(c.dataset.sel);
    if (state.allMatching) {   // bỏ một dòng khi đang "chọn tất cả" → chuyển về chọn theo danh sách đã tải
      state.allMatching = false;
      list.state.items.filter(a => a.id !== user.id).forEach(a => state.selected.add(a.id));
    }
    c.checked ? state.selected.add(id) : state.selected.delete(id);
    syncChkAll();
    renderBulk();
  });

  tbody.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const a = list.find(b.dataset.id);
    if (!a) return;
    ({
      edit: () => openEdit(a), reset: () => openReset(a), buildings: () => openBuildings(a),
      lock: () => toggleStatus(a, 'LOCKED'), unlock: () => toggleStatus(a, 'ACTIVE'), delete: () => confirmDelete(a)
    })[b.dataset.act]();
  });

  $('#pager').onclick = e => {
    const a = e.target.closest('[data-page]');
    if (!a) return;
    e.preventDefault();
    const p = Number(a.dataset.page);
    if (p >= 0 && p < pageCount() && p !== state.page) openPage(p);
  };
  $('#roleTabs').onclick = e => {
    const b = e.target.closest('[data-role]');
    if (b) { state.role = b.dataset.role; reload(); }
  };
  const fQ = $('#fQ');
  fQ.oninput = UI.debounce(() => {
    state.q = fQ.value.trim();
    $('#fQClear').classList.toggle('d-none', !state.q);
    reload();
  }, 350);
  $('#fQClear').onclick = () => { fQ.value = ''; fQ.dispatchEvent(new Event('input')); fQ.focus(); };
  $('#fStatus').onchange = e => { state.status = e.target.value; reload(); };
  $('#fSort').onchange = e => { state.sort = e.target.value; reload(); };
  $('#btnAdd').onclick = openCreate;
  $('#btnExport').onclick = exportCsv;

  renderFilters();
  Http.get('/api/accounts/staff-buildings').then(s => { state.scope = s || {}; }).catch(() => { }).finally(() => reload());
})();
