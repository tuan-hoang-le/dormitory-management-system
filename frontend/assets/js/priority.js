const Priority = {
  MAX_BYTES: 5 * 1024 * 1024,
  STATUS: { PENDING: ['Chờ kiểm tra', 'yellow'], APPROVED: ['Đã xác nhận', 'green'], REJECTED: ['Không chấp nhận', 'red'] },
  badge(status) {
    const [text, color] = this.STATUS[status];
    return `<span class="badge-s b-${color}">${text}</span>`;
  },
  fileUrl: r => `/api/priority-requests/${r.id}/file`,
  fileLink(r) {
    const icon = r.contentType === 'application/pdf' ? 'bi-file-earmark-pdf' : 'bi-image';
    return `<a href="${this.fileUrl(r)}" target="_blank" rel="noopener"><i class="bi ${icon} me-1"></i>${UI.esc(r.fileName)}</a>`;
  },
  proof(r) {
    const preview = r.contentType === 'application/pdf' ? ''
      : `<a href="${this.fileUrl(r)}" target="_blank" rel="noopener"><img src="${this.fileUrl(r)}" alt="Minh chứng" class="img-fluid rounded border d-block mx-auto mb-2" style="max-height:320px"></a>`;
    return `${preview}<div class="small text-break">${this.fileLink(r)} <span class="text-muted">(${Math.max(1, Math.round(r.fileSize / 1024))} KB)</span></div>`;
  },
  handle(r, kind, done) {
    const approve = kind === 'approve';
    UI.modal({
      title: approve ? 'Xác nhận diện ưu tiên' : 'Từ chối minh chứng',
      submitText: approve ? 'Minh chứng hợp lệ, xác nhận' : 'Từ chối',
      submitClass: approve ? 'btn-success' : 'btn-danger',
      size: 'modal-lg',
      body: `<div class="row g-3">
        <div class="col-md-6"><div class="small text-muted">Sinh viên</div><div class="fw-semibold">${UI.esc(r.studentName)} (${UI.esc(r.studentCode)})</div></div>
        <div class="col-md-6"><div class="small text-muted">Diện đang có</div>${UI.esc(r.currentPriorityLabel || 'Không thuộc diện ưu tiên')}</div>
        <div class="col-12"><div class="small text-muted">Diện xin xác nhận</div><div class="fw-semibold">${UI.esc(r.priorityLabel)}</div></div>
        ${r.note ? `<div class="col-12"><div class="small text-muted">Ghi chú của sinh viên</div>${UI.esc(r.note)}</div>` : ''}
        <div class="col-12"><div class="small text-muted mb-1">Minh chứng (bấm để mở to)</div>${this.proof(r)}</div>
        ${approve ? `<div class="col-12"><div class="alert alert-light border small mb-0">Sau khi xác nhận, đơn đăng ký ở của sinh viên được xét theo diện này${r.discountPercent ? ` và tiền phòng giảm <b>${r.discountPercent}%</b> từ hóa đơn lập sau đó` : ''}.</div></div>` : ''}
        ${UI.field(approve ? 'Ghi chú (không bắt buộc)' : 'Lý do từ chối', `<textarea name="note" class="form-control" rows="2" maxlength="500" ${approve ? '' : 'required'}></textarea>`, 12, approve ? '' : 'Sinh viên nhận được lý do này và có thể gửi lại minh chứng khác.')}
      </div>`,
      onSubmit: async d => {
        await Http.post(`/api/priority-requests/${r.id}/${kind}`, { note: d.note || null });
        UI.toast(approve ? 'Đã xác nhận diện ưu tiên' : 'Đã từ chối và báo lại sinh viên');
        done();
      }
    });
  },
  submit(current, discounts, done) {
    const percent = Object.fromEntries(discounts.map(x => [x.priorityGroup, x.percent]));
    UI.modal({
      title: 'Gửi minh chứng diện ưu tiên', submitText: 'Gửi nhân viên kiểm tra', size: 'modal-lg',
      body: `<div class="row g-3">
        ${UI.field('Diện ưu tiên', `<select name="priorityGroup" class="form-select" required><option value="">Chọn diện ưu tiên</option>${PRIORITY_GROUPS.map(([k, v]) =>
          `<option value="${k}" ${k === current ? 'selected' : ''}>${UI.esc(v)}${percent[k] ? ` (giảm ${percent[k]}% tiền phòng)` : ''}</option>`).join('')}</select>`)}
        ${UI.field('Ảnh hoặc file minh chứng', '<input name="file" type="file" class="form-control" accept="image/jpeg,image/png,image/webp,application/pdf" required>', 12,
          'Ảnh JPG, PNG, WEBP hoặc file PDF, tối đa 5 MB. Ví dụ: sổ hộ nghèo, thẻ thương binh, giấy xác nhận của địa phương. Nhiều trang thì gộp thành một file PDF.')}
        <div class="col-12 d-none text-center" data-preview><img alt="Xem trước" class="img-fluid rounded border" style="max-height:260px"></div>
        ${UI.field('Ghi chú (không bắt buộc)', '<textarea name="note" class="form-control" rows="2" maxlength="500"></textarea>')}
      </div>`,
      onShown: api => {
        const box = api.el.querySelector('[data-preview]');
        api.form.file.onchange = () => {
          const file = api.form.file.files[0];
          const image = !!file && file.type.startsWith('image/');
          box.classList.toggle('d-none', !image);
          if (image) {
            const url = URL.createObjectURL(file);
            const img = box.querySelector('img');
            img.onload = img.onerror = () => URL.revokeObjectURL(url);
            img.src = url;
          }
          api.error(file && file.size > this.MAX_BYTES ? 'File minh chứng tối đa 5 MB, hãy chọn file nhỏ hơn' : '');
        };
      },
      onSubmit: async (d, api) => {
        if (api.form.file.files[0].size > this.MAX_BYTES) throw new Error('File minh chứng tối đa 5 MB, hãy chọn file nhỏ hơn');
        await Http.upload('/api/priority-requests', new FormData(api.form));
        UI.toast('Đã gửi minh chứng, chờ nhân viên kiểm tra');
        done();
      }
    });
  }
};
