const FeeTargets = {
  html: `<div class="row g-3">
    <div class="col-md-5">
      <label class="form-label small fw-semibold">1. Chọn phòng <span class="text-muted fw-normal">(chọn được nhiều phòng)</span></label>
      <input class="form-control form-control-sm mb-2" data-ft="roomQuery" placeholder="Tìm phòng, VD: A1" autocomplete="off">
      <div class="d-flex gap-2 mb-2"><button type="button" class="btn btn-sm btn-outline-primary" data-ft="roomsAll">Chọn hết phòng đang hiện</button>
        <button type="button" class="btn btn-sm btn-light" data-ft="roomsNone">Bỏ hết</button></div>
      <div class="border rounded-3 p-2" data-ft="rooms" style="height:280px;overflow:auto"></div>
    </div>
    <div class="col-md-7">
      <label class="form-label small fw-semibold">2. Chọn sinh viên <span class="text-muted fw-normal">(bỏ tích người được miễn)</span></label>
      <input class="form-control form-control-sm mb-2" data-ft="studentQuery" placeholder="Tìm thêm sinh viên theo họ tên hoặc mã SV..." autocomplete="off">
      <div class="small text-muted mb-2" data-ft="hint" style="min-height:31px"></div>
      <div class="border rounded-3 p-2" data-ft="students" style="height:280px;overflow:auto"></div>
    </div>
    <div class="col-12"><div class="alert alert-light border py-2 mb-0" data-ft="summary"></div></div>
  </div>`,

  bind(root, amount) {
    const LIMIT = 100;
    const $ = name => root.querySelector(`[data-ft="${name}"]`);
    const REASON = { NO_INVOICE: 'Chưa có hóa đơn kỳ này', LOCKED: 'Hóa đơn đã ghi nhận thanh toán' };
    const st = { rows: [], rooms: new Set(), extra: new Set(), excluded: new Set(), token: 0 };
    const inRooms = r => r.roomId != null && st.rooms.has(r.roomId);
    const livesInChosenRoom = id => st.rows.some(r => r.studentId === id && inRooms(r));
    const byRoom = (a, b) => (a || '~').localeCompare(b || '~', 'vi', { numeric: true });

    const pickedIds = () => new Set(st.rows
      .filter(r => r.state === 'OK' && !st.excluded.has(r.studentId) && (inRooms(r) || st.extra.has(r.studentId)))
      .map(r => r.studentId));

    const shownRooms = () => {
      const map = new Map();
      st.rows.filter(r => r.roomId != null).forEach(r => {
        if (!map.has(r.roomId)) map.set(r.roomId, { id: r.roomId, code: r.roomCode, n: 0 });
        map.get(r.roomId).n++;
      });
      const query = Pickers.fold($('roomQuery').value);
      return [...map.values()].filter(r => Pickers.fold(r.code).includes(query)).sort((a, b) => byRoom(a.code, b.code));
    };

    const renderRooms = () => {
      $('rooms').innerHTML = shownRooms().map(r => `<label class="d-flex align-items-center gap-2 py-1 px-1">
        <input type="checkbox" class="form-check-input m-0" data-room="${r.id}" ${st.rooms.has(r.id) ? 'checked' : ''}>
        <span class="fw-semibold">${UI.esc(r.code)}</span><span class="small text-muted ms-auto">${r.n} sinh viên</span></label>`).join('')
        || '<div class="small text-muted p-2">Không có phòng phù hợp có sinh viên ở trong kỳ này</div>';
    };

    const renderStudents = () => {
      const query = $('studentQuery').value.trim();
      const picked = pickedIds();
      const rows = st.rows.filter(r => query ? Pickers.matches(r, query) : inRooms(r) || st.extra.has(r.studentId))
        .sort((a, b) => byRoom(a.roomCode, b.roomCode) || a.fullName.localeCompare(b.fullName, 'vi'));
      $('hint').textContent = query
        ? `Tìm thấy ${rows.length} sinh viên. Xóa ô tìm để xem lại danh sách đã chọn.`
        : 'Chọn phòng thì sinh viên trong phòng hiện ra và được tích sẵn.';
      let last = null;
      const shown = query ? rows.slice(0, LIMIT) : rows;
      const html = shown.map(r => {
        const room = r.roomCode ? `Phòng ${r.roomCode}` : 'Không ở phòng nào';
        const head = room !== last ? `<div class="small fw-bold text-primary mt-1">${UI.esc(room)}</div>` : '';
        last = room;
        const ok = r.state === 'OK';
        return `${head}<label class="d-flex align-items-start gap-2 py-1 px-1 ${ok ? '' : 'opacity-50'}">
          <input type="checkbox" class="form-check-input mt-1" data-student="${r.studentId}" ${picked.has(r.studentId) ? 'checked' : ''} ${ok ? '' : 'disabled'}>
          <span>${UI.esc(r.fullName)} <span class="small text-muted">${UI.esc(r.studentCode)}</span>
          ${r.priorityLabel ? `<span class="badge text-bg-warning text-wrap text-start">${UI.esc(r.priorityLabel)}</span>` : ''}
          ${ok ? '' : `<span class="small text-danger">${REASON[r.state]}</span>`}</span></label>`;
      }).join('');
      const more = rows.length > shown.length ? `<div class="small text-muted p-1">Còn ${rows.length - shown.length} sinh viên khác, gõ thêm để thu hẹp</div>` : '';
      $('students').innerHTML = html ? html + more
        : `<div class="small text-muted p-2">${query ? 'Không tìm thấy sinh viên phù hợp' : 'Chưa chọn phòng hoặc sinh viên nào'}</div>`;
    };

    const renderSummary = () => {
      const picked = pickedIds();
      const left = new Set(st.rows.filter(r => inRooms(r) && !picked.has(r.studentId)).map(r => r.studentId)).size;
      const total = picked.size * (Number(amount.value) || 0);
      $('summary').innerHTML = `Thu của <b>${picked.size}</b> sinh viên${st.rooms.size ? ` · ${st.rooms.size} phòng` : ''}`
        + (left ? ` · không thu ${left} sinh viên trong các phòng đã chọn` : '')
        + (total ? ` · tổng <b>${UI.money(total)}</b>` : '');
    };
    const render = () => { renderRooms(); renderStudents(); renderSummary(); };

    const setRoom = (id, on) => {
      if (on) st.rooms.add(id); else st.rooms.delete(id);
      st.rows.filter(r => r.roomId === id).forEach(r => {
        st.excluded.delete(r.studentId);
        if (!on) st.extra.delete(r.studentId);
      });
    };

    $('roomQuery').oninput = renderRooms;
    $('studentQuery').oninput = renderStudents;
    amount.addEventListener('input', renderSummary);
    [$('roomQuery'), $('studentQuery')].forEach(i => { i.onkeydown = e => { if (e.key === 'Enter') e.preventDefault(); }; });
    $('rooms').onchange = e => { setRoom(Number(e.target.dataset.room), e.target.checked); renderStudents(); renderSummary(); };
    $('roomsAll').onclick = () => { shownRooms().filter(r => !st.rooms.has(r.id)).forEach(r => setRoom(r.id, true)); render(); };
    $('roomsNone').onclick = () => { st.rooms.clear(); st.extra.clear(); st.excluded.clear(); render(); };
    $('students').onchange = e => {
      const id = Number(e.target.dataset.student);
      if (e.target.checked) {
        st.excluded.delete(id);
        if (!livesInChosenRoom(id)) st.extra.add(id);
      } else {
        st.extra.delete(id);
        if (livesInChosenRoom(id)) st.excluded.add(id);
      }
      const scroll = $('students').scrollTop;
      renderStudents();
      $('students').scrollTop = scroll;
      renderSummary();
    };

    return {
      ids: () => [...pickedIds()],
      async load(period) {
        const token = ++st.token;
        st.rows = [];
        render();
        if (!period) return;
        $('rooms').innerHTML = $('students').innerHTML = '<div class="text-center p-3"><span class="spinner-border spinner-border-sm"></span></div>';
        let rows = [];
        try {
          rows = await Http.get('/api/fees/candidates', { billingPeriod: period });
        } finally {
          if (token === st.token) {
            st.rows = rows;
            const rooms = new Set(rows.map(r => r.roomId));
            [...st.rooms].filter(id => !rooms.has(id)).forEach(id => st.rooms.delete(id));
            render();
          }
        }
      }
    };
  }
};
