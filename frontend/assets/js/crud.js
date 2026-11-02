/**
 * Bảng CRUD dùng chung: tìm kiếm, lọc, thêm/sửa/xóa qua modal Bootstrap.
 * cfg: { entity, columns[{key,label,render}], fields[{key,label,type,options,required,readonly}],
 *        canAdd, canEdit, canDelete, filter(row), defaults(), searchText(row), onSaved(row), extraActions(row) }
 */
const CRUD = {
  mount(sel, cfg) {
    const root = document.querySelector(sel);
    const state = { q: '' };
    const opts = f => (typeof f.options === 'function' ? f.options() : f.options) || [];

    root.innerHTML = `
      <div class="card-x">
        <div class="d-flex flex-wrap gap-2 justify-content-between mb-3">
          <div class="input-group" style="max-width:340px">
            <span class="input-group-text bg-white"><i class="bi bi-search"></i></span>
            <input id="crudSearch" class="form-control" placeholder="Tìm kiếm...">
          </div>
          ${cfg.canAdd ? `<button class="btn btn-primary" id="crudAdd"><i class="bi bi-plus-lg me-1"></i>${cfg.addLabel || 'Thêm mới'}</button>` : ''}
        </div>
        <div class="table-responsive"><table class="table table-x">
          <thead><tr>${cfg.columns.map(c => `<th>${c.label}</th>`).join('')}<th class="text-end">Thao tác</th></tr></thead>
          <tbody id="crudBody"></tbody></table></div>
        <div class="text-muted small mt-2" id="crudCount"></div>
      </div>
      <div class="modal fade" id="crudModal" tabindex="-1"><div class="modal-dialog modal-dialog-centered"><form class="modal-content" id="crudForm">
        <div class="modal-header"><h5 class="modal-title" id="crudTitle"></h5><button type="button" class="btn-close" data-bs-dismiss="modal"></button></div>
        <div class="modal-body row g-3" id="crudFields"></div>
        <div class="modal-footer"><button type="button" class="btn btn-light" data-bs-dismiss="modal">Hủy</button><button class="btn btn-primary">Lưu</button></div>
      </form></div></div>`;

    const modal = new bootstrap.Modal(root.querySelector('#crudModal'));
    const body = root.querySelector('#crudBody');

    const render = () => {
      let rows = API.list(cfg.entity);
      if (cfg.filter) rows = rows.filter(cfg.filter);
      if (state.q) rows = rows.filter(r => JSON.stringify(cfg.searchText ? cfg.searchText(r) : r).toLowerCase().includes(state.q));
      body.innerHTML = rows.map(r => `<tr>${cfg.columns.map(c => `<td>${c.render ? c.render(r) : (r[c.key] ?? '')}</td>`).join('')}
        <td class="text-end text-nowrap">${(cfg.extraActions ? cfg.extraActions(r) : '')}
          ${cfg.canEdit ? `<button class="btn btn-sm btn-light" data-edit="${r.id}"><i class="bi bi-pencil-square text-primary"></i></button>` : ''}
          ${cfg.canDelete ? `<button class="btn btn-sm btn-light" data-del="${r.id}"><i class="bi bi-trash text-danger"></i></button>` : ''}</td></tr>`).join('')
        || `<tr><td colspan="${cfg.columns.length + 1}" class="text-center text-muted py-4">Không có dữ liệu</td></tr>`;
      root.querySelector('#crudCount').textContent = `${rows.length} bản ghi`;
    };

    const openForm = row => {
      const data = row || (cfg.defaults ? cfg.defaults() : {});
      root.querySelector('#crudTitle').textContent = row ? 'Cập nhật' : (cfg.addLabel || 'Thêm mới');
      root.querySelector('#crudFields').innerHTML = cfg.fields.map(f => {
        const v = data[f.key] ?? '';
        const common = `name="${f.key}" class="${f.type === 'select' ? 'form-select' : 'form-control'}" ${f.required ? 'required' : ''} ${f.readonly ? 'disabled' : ''}`;
        let input;
        if (f.type === 'select') input = `<select ${common}>${opts(f).map(o => { const ov = o.value ?? o, ol = o.label ?? o; return `<option value="${ov}" ${ov == v ? 'selected' : ''}>${ol}</option>`; }).join('')}</select>`;
        else if (f.type === 'textarea') input = `<textarea ${common} rows="3">${v}</textarea>`;
        else input = `<input type="${f.type || 'text'}" value="${v}" ${common}>`;
        return `<div class="col-md-${f.type === 'textarea' ? 12 : 6}"><label class="form-label small fw-semibold">${f.label}</label>${input}</div>`;
      }).join('');
      root.querySelector('#crudForm').dataset.id = row ? row.id : '';
      modal.show();
    };

    root.querySelector('#crudSearch').oninput = e => { state.q = e.target.value.toLowerCase(); render(); };
    const addBtn = root.querySelector('#crudAdd'); if (addBtn) addBtn.onclick = () => openForm(null);
    body.onclick = e => {
      const ed = e.target.closest('[data-edit]'), dl = e.target.closest('[data-del]');
      if (ed) openForm(API.get(cfg.entity, ed.dataset.edit));
      if (dl && confirm('Bạn chắc chắn muốn xóa?')) { API.remove(cfg.entity, dl.dataset.del); render(); }
    };
    root.querySelector('#crudForm').onsubmit = e => {
      e.preventDefault();
      const fd = new FormData(e.target), obj = {};
      cfg.fields.forEach(f => {
        if (f.readonly) return;
        let v = fd.get(f.key);
        if (f.type === 'number' || f.number) v = v === '' ? null : Number(v);
        else if (f.type === 'select' && f.number) v = v === '' ? null : Number(v);
        obj[f.key] = v;
      });
      if (e.target.dataset.id) obj.id = Number(e.target.dataset.id);
      const saved = API.save(cfg.entity, { ...(cfg.defaults && !obj.id ? cfg.defaults() : {}), ...obj });
      if (cfg.onSaved) cfg.onSaved(saved);
      modal.hide(); render();
    };
    root.addEventListener('crud:refresh', render);
    render();
    return { refresh: render };
  }
};
