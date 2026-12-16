const Pickers = {
  fold: s => String(s || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/đ/g, 'd').replace(/\s+/g, ' ').trim(),

  matches(student, query) {
    const text = Pickers.fold(`${student.studentCode} ${student.fullName} ${student.roomCode || ''}`);
    return Pickers.fold(query).split(' ').every(word => text.includes(word));
  },

  studentHtml: (placeholder = 'Gõ họ tên hoặc mã sinh viên...') => `<div data-student-picker>
    <input type="hidden" name="studentId">
    <div class="input-group"><span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
      <input type="text" class="form-control" data-sp-input placeholder="${placeholder}" autocomplete="off">
      <button type="button" class="btn btn-outline-secondary d-none" data-sp-clear title="Bỏ chọn"><i class="bi bi-x-lg"></i></button></div>
    <div class="list-group mt-1 d-none" data-sp-list style="max-height:240px;overflow:auto"></div>
  </div>`,

  bindStudent(root, students, { required = false, currentId = null } = {}) {
    const LIMIT = 30;
    const box = root.querySelector('[data-student-picker]');
    const hidden = box.querySelector('[name=studentId]');
    const input = box.querySelector('[data-sp-input]');
    const list = box.querySelector('[data-sp-list]');
    const clear = box.querySelector('[data-sp-clear]');
    let found = [], active = 0;
    const label = s => `${s.fullName} (${s.studentCode})${s.roomCode ? ' - phòng ' + s.roomCode : ''}`;
    const validate = () => input.setCustomValidity(
      hidden.value || (!required && !input.value.trim()) ? '' : 'Hãy chọn một sinh viên trong danh sách kết quả');
    const close = () => list.classList.add('d-none');
    const choose = s => {
      hidden.value = s ? s.id : '';
      input.value = s ? label(s) : '';
      clear.classList.toggle('d-none', !s);
      close();
      validate();
    };
    const show = () => {
      const all = students.filter(s => Pickers.matches(s, input.value));
      found = all.slice(0, LIMIT);
      active = 0;
      const items = found.map((s, i) => `<button type="button" class="list-group-item list-group-item-action py-2 ${i === 0 ? 'active' : ''}" data-i="${i}">
          <span class="fw-semibold">${UI.esc(s.fullName)}</span> <span class="small">${UI.esc(s.studentCode)}${s.roomCode ? ' · phòng ' + UI.esc(s.roomCode) : ''}</span></button>`).join('');
      const more = all.length > LIMIT ? `<div class="list-group-item small text-muted py-1">Còn ${all.length - LIMIT} sinh viên khác, gõ thêm để thu hẹp</div>` : '';
      list.innerHTML = items ? items + more : '<div class="list-group-item small text-muted">Không tìm thấy sinh viên phù hợp</div>';
      list.classList.remove('d-none');
    };
    const move = step => {
      if (!found.length) return;
      active = (active + step + found.length) % found.length;
      list.querySelectorAll('[data-i]').forEach((b, i) => {
        b.classList.toggle('active', i === active);
        if (i === active) b.scrollIntoView({ block: 'nearest' });
      });
    };
    input.oninput = () => { hidden.value = ''; clear.classList.add('d-none'); validate(); show(); };
    input.onfocus = () => { if (!hidden.value) show(); };
    input.onkeydown = e => {
      const open = !list.classList.contains('d-none');
      if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
        e.preventDefault();
        if (open) move(e.key === 'ArrowDown' ? 1 : -1); else show();
      } else if (e.key === 'Enter' && open) {
        e.preventDefault();
        if (found[active]) choose(found[active]);
      } else if (e.key === 'Escape' && open) {
        e.preventDefault();
        e.stopPropagation();
        close();
      }
    };
    input.onblur = close;
    list.onmousedown = e => {
      e.preventDefault();
      const b = e.target.closest('[data-i]');
      if (b) choose(found[b.dataset.i]);
    };
    clear.onclick = () => { choose(null); input.focus(); };
    choose(currentId == null ? null : students.find(s => s.id == currentId) || null);
  }
};
