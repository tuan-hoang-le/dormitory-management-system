(() => {
  const user = Layout.mount('registrations', 'Đăng ký & phân phòng');
  if (!user) return;
  const isStaff = can('registrations.review');
  const root = document.getElementById('content');
  const state = { tab: DeepLink.take('tab') === 'assignments' ? 'assignments' : 'registrations', q: '', regStatus: '', asgStatus: '', regs: [], assignments: [] };
  let focusId = DeepLink.take('id');

  root.innerHTML = `
    <ul class="nav nav-tabs mb-3" id="tabs">
      <li class="nav-item"><a class="nav-link ${state.tab === 'registrations' ? 'active' : ''}" href="#" data-tab="registrations">Yêu cầu đăng ký</a></li>
      <li class="nav-item"><a class="nav-link ${state.tab === 'assignments' ? 'active' : ''}" href="#" data-tab="assignments">${isStaff ? 'Phân phòng & Chuyển phòng' : 'Lịch sử ở của tôi'}</a></li>
    </ul>
    <div class="card-x" id="panel"></div>`;

  const panel = root.querySelector('#panel');

  const renderRegistrations = () => {
    panel.innerHTML = `
      <div class="alert alert-info d-none mb-3" id="regNotice"></div>
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          ${isStaff ? `<div class="input-group" style="max-width:260px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" aria-label="Tìm kiếm đăng ký" placeholder="Mã SV, họ tên, mã phòng..." value="${UI.esc(state.q)}"></div>` : ''}
          <select id="fRegStatus" class="form-select" aria-label="Lọc trạng thái đăng ký" style="width:auto">${UI.options('registration', state.regStatus, 'Tất cả trạng thái')}</select>
        </div>
        ${!isStaff ? '<button class="btn btn-primary d-none" id="btnRegister"><i class="bi bi-plus-lg me-1"></i>Đăng ký ở KTX</button>' : ''}
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Sinh viên</th><th>Phòng mong muốn</th><th>Phòng được phân</th><th>Ngày gửi</th><th>Trạng thái</th><th>Người duyệt / Lý do</th><th class="text-end">Thao tác</th></tr></thead>
        <tbody id="tbody">${UI.loading(7)}</tbody></table></div>`;

    const tbody = panel.querySelector('#tbody');
    if (isStaff) panel.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); loadRegs(); });
    panel.querySelector('#fRegStatus').onchange = e => { state.regStatus = e.target.value; loadRegs(); };
    const btnReg = panel.querySelector('#btnRegister');
    if (btnReg) btnReg.onclick = openRegister;

    const loadRegs = async () => {
      tbody.innerHTML = UI.loading(7);
      try {
        const [regs, residence] = await Promise.all([
          Http.get('/api/registrations', { q: state.q, status: state.regStatus }),
          !isStaff ? Http.get('/api/lookups/my-residence') : Promise.resolve(null)
        ]);
        state.regs = regs;
        if (!isStaff) {
          const notice = panel.querySelector('#regNotice');
          const hasPending = regs.some(r => r.status === 'PENDING');
          if (residence && residence.roomId) {
            btnReg.classList.add('d-none');
            notice.classList.remove('d-none');
            notice.innerHTML = `<i class="bi bi-house-check me-2"></i>Bạn đang cư trú tại phòng <b>${UI.esc(residence.roomCode)}</b> (từ ${UI.date(residence.since)}) nên không cần gửi đăng ký ở mới.`;
          } else if (hasPending) {
            btnReg.classList.add('d-none');
            notice.classList.remove('d-none');
            notice.innerHTML = '<i class="bi bi-hourglass-split me-2"></i>Bạn đang có yêu cầu đăng ký chờ duyệt. Vui lòng chờ nhân viên xử lý hoặc hủy đơn cũ trước khi gửi đơn mới.';
          } else {
            btnReg.classList.remove('d-none');
            notice.classList.add('d-none');
          }
        }
        tbody.innerHTML = state.regs.map(r => `<tr data-row-id="${r.id}">
          <td><div class="fw-semibold">${UI.esc(r.studentName)}</div><div class="small text-muted">${UI.esc(r.studentCode)}${r.className ? ' · ' + UI.esc(r.className) : ''}</div></td>
          <td>${UI.esc(r.preferredRoomCode || 'Không chọn')}</td>
          <td>${r.assignedRoomCode ? `<span class="badge-s b-blue">${UI.esc(r.assignedRoomCode)}</span>` : '—'}</td>
          <td class="text-nowrap small">${UI.datetime(r.registeredAt)}</td>
          <td>${UI.badge('registration', r.status)}</td>
          <td class="small">${r.reviewedByName ? UI.esc(r.reviewedByName) : '—'}${r.rejectionReason ? `<div class="text-danger">${UI.esc(r.rejectionReason)}</div>` : ''}</td>
          <td class="text-end text-nowrap">
            ${isStaff && r.status === 'PENDING' ? `<button class="btn btn-sm btn-success me-1" data-act="approve" data-id="${r.id}">Duyệt</button>
              <button class="btn btn-sm btn-outline-danger" data-act="reject" data-id="${r.id}">Từ chối</button>` : ''}
            ${!isStaff && r.status === 'PENDING' ? `<button class="btn btn-sm btn-outline-danger" data-act="cancel" data-id="${r.id}">Hủy đơn</button>` : ''}
          </td></tr>`).join('') || UI.empty(7);
        if (focusId) { DeepLink.highlight(tbody, focusId); focusId = null; }
      } catch (e) { tbody.innerHTML = UI.errorRow(7, e.message); }
    };

    tbody.onclick = e => {
      const b = e.target.closest('[data-act]');
      if (!b) return;
      const r = state.regs.find(x => x.id == b.dataset.id);
      if (b.dataset.act === 'approve') openApprove(r, loadRegs);
      else if (b.dataset.act === 'reject') openReject(r, loadRegs);
      else if (b.dataset.act === 'cancel') cancelReg(r, loadRegs);
    };
    loadRegs();
  };

  const renderAssignments = () => {
    const asgCols = isStaff ? 7 : 6;
    panel.innerHTML = `
      <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
        <div class="d-flex flex-wrap gap-2">
          ${isStaff ? `<div class="input-group" style="max-width:260px"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="fQ" class="form-control" aria-label="Tìm kiếm phân phòng" placeholder="Mã SV, họ tên, mã phòng..." value="${UI.esc(state.q)}"></div>` : ''}
          <select id="fAsgStatus" class="form-select" aria-label="Lọc trạng thái cư trú" style="width:auto">${UI.options('assignment', state.asgStatus, 'Tất cả trạng thái')}</select>
        </div>
        ${isStaff ? '<button class="btn btn-primary" id="btnAssign"><i class="bi bi-plus-lg me-1"></i>Phân phòng trực tiếp</button>' : ''}
      </div>
      <div class="table-responsive"><table class="table table-x">
        <thead><tr><th>Sinh viên</th><th>Phòng</th><th>Ngày bắt đầu</th><th>Ngày kết thúc</th><th>Trạng thái</th><th>Lý do / Người thực hiện</th>${isStaff ? '<th class="text-end">Thao tác</th>' : ''}</tr></thead>
        <tbody id="tbody">${UI.loading(asgCols)}</tbody></table></div>`;

    const tbody = panel.querySelector('#tbody');
    if (isStaff) panel.querySelector('#fQ').oninput = UI.debounce(e => { state.q = e.target.value.trim(); loadAsg(); });
    panel.querySelector('#fAsgStatus').onchange = e => { state.asgStatus = e.target.value; loadAsg(); };
    const btnAssign = panel.querySelector('#btnAssign');
    if (btnAssign) btnAssign.onclick = () => openDirectAssign(loadAsg);

    const loadAsg = async () => {
      tbody.innerHTML = UI.loading(asgCols);
      try {
        state.assignments = await Http.get('/api/assignments', { q: state.q, status: state.asgStatus });
        tbody.innerHTML = state.assignments.map(a => `<tr>
          <td><div class="fw-semibold">${UI.esc(a.studentName)}</div><div class="small text-muted">${UI.esc(a.studentCode)}</div></td>
          <td><span class="badge-s b-blue">${UI.esc(a.roomCode)}</span></td>
          <td class="text-nowrap">${UI.date(a.startDate)}</td>
          <td class="text-nowrap">${UI.date(a.endDate)}</td>
          <td>${UI.badge('assignment', a.status)}</td>
          <td class="small">${UI.esc(a.reason || '—')}${a.assignedByName ? `<div class="text-muted">Bởi ${UI.esc(a.assignedByName)}</div>` : ''}</td>
          ${isStaff ? `<td class="text-end text-nowrap">
            ${a.status === 'ACTIVE' ? `<button class="btn btn-sm btn-outline-primary me-1" data-act="transfer" data-id="${a.id}">Chuyển phòng</button>
              ${a.hasActiveContract
                ? '<button class="btn btn-sm btn-outline-secondary" disabled title="Sinh viên đang có hợp đồng hiệu lực — kết thúc tại mục Hợp đồng">Trả phòng</button>'
                : `<button class="btn btn-sm btn-outline-danger" data-act="checkout" data-id="${a.id}">Trả phòng</button>`}` : ''}
          </td>` : ''}</tr>`).join('') || UI.empty(asgCols);
      } catch (e) { tbody.innerHTML = UI.errorRow(asgCols, e.message); }
    };

    tbody.onclick = e => {
      const b = e.target.closest('[data-act]');
      if (!b) return;
      const a = state.assignments.find(x => x.id == b.dataset.id);
      if (b.dataset.act === 'transfer') openTransfer(a, loadAsg);
      else if (b.dataset.act === 'checkout') openCheckout(a, loadAsg);
    };
    loadAsg();
  };

  const roomOptions = (rooms, selectedId, allowEmpty) => `
    <select name="roomId" class="form-select" ${allowEmpty ? '' : 'required'}>
      <option value="">${allowEmpty ? '-- Không chọn trước (nhân viên sắp xếp) --' : '-- Chọn phòng còn chỗ --'}</option>
      ${rooms.map(r => `<option value="${r.id}" ${r.id == selectedId ? 'selected' : ''}>${UI.esc(r.roomCode)} - ${UI.esc(r.roomType || '')} (còn ${r.freeSlots}/${r.capacity} chỗ)</option>`).join('')}
    </select>`;

  const openRegister = async () => {
    let rooms = [];
    try { rooms = await Http.get('/api/rooms/available'); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Đăng ký ở ký túc xá', submitText: 'Gửi yêu cầu',
      body: `<div class="row g-3">
        ${UI.field('Phòng mong muốn (chỉ hiển thị phòng còn chỗ)', roomOptions(rooms, null, true), 12, 'Phòng mong muốn chỉ là nguyện vọng; nhân viên KTX sẽ xác nhận phòng thực tế khi duyệt.')}
      </div>`,
      onSubmit: async d => {
        await Http.post('/api/registrations', { preferredRoomId: d.roomId ? Number(d.roomId) : null });
        UI.toast('Đã gửi yêu cầu đăng ký ở KTX');
        renderRegistrations();
      }
    });
  };

  const openApprove = async (r, reload) => {
    let rooms = [];
    try { rooms = await Http.get('/api/rooms/available'); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: `Duyệt đăng ký & phân phòng — ${r.studentName}`, submitText: 'Duyệt & phân phòng', submitClass: 'btn-success',
      body: `<div class="row g-3">
        <div class="col-12 small text-muted">Sinh viên: <b>${UI.esc(r.studentName)} (${UI.esc(r.studentCode)})</b> · Nguyện vọng: <b>${UI.esc(r.preferredRoomCode || 'Không chọn')}</b></div>
        ${UI.field('Phòng phân bổ thực tế', roomOptions(rooms, r.preferredRoomId, false), 12)}
        ${UI.field('Ngày bắt đầu cư trú', `<input name="startDate" type="date" class="form-control" value="${UI.today()}" required>`, 6)}
        ${UI.field('Ghi chú', '<input name="reason" class="form-control" maxlength="500" placeholder="Phân phòng theo đăng ký">', 6)}
      </div>`,
      onSubmit: async d => {
        await Http.post(`/api/registrations/${r.id}/approve`, { roomId: Number(d.roomId), startDate: d.startDate, reason: d.reason || null });
        UI.toast('Đã duyệt và phân phòng thành công');
        reload();
      }
    });
  };

  const openReject = (r, reload) => UI.modal({
    title: `Từ chối đăng ký — ${r.studentName}`, submitText: 'Từ chối', submitClass: 'btn-danger',
    body: UI.field('Lý do từ chối', '<input name="reason" class="form-control" maxlength="500" required>'),
    onSubmit: async d => {
      await Http.post(`/api/registrations/${r.id}/reject`, { reason: d.reason.trim() });
      UI.toast('Đã từ chối yêu cầu đăng ký');
      reload();
    }
  });

  const cancelReg = async (r, reload) => {
    try {
      await Http.post(`/api/registrations/${r.id}/cancel`);
      UI.toast('Đã hủy yêu cầu đăng ký');
      reload();
    } catch (e) { UI.toast(e.message, 'error'); }
  };

  const openDirectAssign = async reload => {
    let students = [], rooms = [];
    try {
      [students, rooms] = await Promise.all([Http.get('/api/students', { status: 'ACTIVE', residing: false }), Http.get('/api/rooms/available')]);
    } catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: 'Phân phòng cho sinh viên', submitText: 'Phân phòng',
      body: `<div class="row g-3">
        ${UI.field('Sinh viên chưa có phòng', `<select name="studentId" class="form-select" required><option value="">-- Chọn sinh viên --</option>
          ${students.map(s => `<option value="${s.id}">${UI.esc(s.studentCode)} - ${UI.esc(s.fullName)}</option>`).join('')}</select>`, 12)}
        ${UI.field('Phòng còn chỗ', roomOptions(rooms, null, false), 12)}
        ${UI.field('Ngày bắt đầu', `<input name="startDate" type="date" class="form-control" value="${UI.today()}" required>`, 6)}
        ${UI.field('Lý do / Ghi chú', '<input name="reason" class="form-control" maxlength="500">', 6)}
      </div>`,
      onSubmit: async d => {
        await Http.post('/api/assignments', { studentId: Number(d.studentId), roomId: Number(d.roomId), startDate: d.startDate, reason: d.reason || null });
        UI.toast('Đã phân phòng thành công');
        reload();
      }
    });
  };

  const openTransfer = async (a, reload) => {
    let rooms = [];
    try { rooms = (await Http.get('/api/rooms/available')).filter(r => r.id !== a.roomId); }
    catch (e) { UI.toast(e.message, 'error'); return; }
    UI.modal({
      title: `Chuyển phòng — ${a.studentName}`, submitText: 'Xác nhận chuyển',
      body: `<div class="row g-3">
        <div class="col-12 small text-muted">Phòng hiện tại: <b>${UI.esc(a.roomCode)}</b> (vào ở từ ${UI.date(a.startDate)})</div>
        ${UI.field('Phòng mới (còn chỗ)', `<select name="newRoomId" class="form-select" required><option value="">-- Chọn phòng mới --</option>
          ${rooms.map(r => `<option value="${r.id}">${UI.esc(r.roomCode)} - ${UI.esc(r.roomType || '')} (còn ${r.freeSlots}/${r.capacity} chỗ)</option>`).join('')}</select>`, 12)}
        ${UI.field('Ngày chuyển phòng', `<input name="transferDate" type="date" class="form-control" value="${UI.today()}" min="${a.startDate}" required>`, 6)}
        ${UI.field('Lý do chuyển phòng', '<input name="reason" class="form-control" maxlength="500" required>', 6)}
      </div>`,
      onSubmit: async d => {
        await Http.post('/api/assignments/transfer', { studentId: a.studentId, newRoomId: Number(d.newRoomId), transferDate: d.transferDate, reason: d.reason.trim() });
        UI.toast('Đã chuyển phòng thành công');
        reload();
      }
    });
  };

  const openCheckout = (a, reload) => UI.modal({
    title: `Trả phòng ${a.roomCode} — ${a.studentName}`, submitText: 'Xác nhận trả phòng', submitClass: 'btn-danger',
    body: `<div class="row g-3">
      ${UI.field('Ngày trả phòng', `<input name="endDate" type="date" class="form-control" value="${UI.today()}" min="${a.startDate}" required>`, 6)}
      ${UI.field('Lý do', '<input name="reason" class="form-control" maxlength="500" placeholder="Kết thúc cư trú">', 6)}
    </div>`,
    onSubmit: async d => {
      await Http.post('/api/assignments/checkout', { studentId: a.studentId, endDate: d.endDate, reason: d.reason || null });
      UI.toast('Đã ghi nhận trả phòng');
      reload();
    }
  });

  root.querySelector('#tabs').onclick = e => {
    const link = e.target.closest('[data-tab]');
    if (!link) return;
    e.preventDefault();
    state.tab = link.dataset.tab;
    root.querySelectorAll('#tabs .nav-link').forEach(el => el.classList.toggle('active', el === link));
    state.tab === 'registrations' ? renderRegistrations() : renderAssignments();
  };

  state.tab === 'assignments' ? renderAssignments() : renderRegistrations();
})();
