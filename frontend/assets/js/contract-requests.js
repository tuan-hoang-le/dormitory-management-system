const ContractRequests = {
  TYPE: { EXTEND: 'Gia hạn', TERMINATE: 'Chấm dứt / hủy' },
  nextDay(d) {
    const x = new Date(`${d}T00:00:00Z`);
    x.setUTCDate(x.getUTCDate() + 1);
    return x.toISOString().slice(0, 10);
  },
  handle(r, kind, done) {
    const extend = r.type === 'EXTEND';
    const draft = r.contractStatus === 'DRAFT';
    const dateField = kind !== 'approve' || (!extend && draft) ? ''
      : extend ? UI.field('Gia hạn đến ngày', `<input name="date" type="date" class="form-control" value="${r.requestedDate || ''}" min="${this.nextDay(r.contractEndDate)}" required>`, 6)
        : UI.field('Ngày trả phòng', `<input name="date" type="date" class="form-control" value="${r.requestedDate || UI.today()}" max="${r.contractEndDate || ''}" required>`, 6, 'Ngày trong tương lai: hợp đồng rút ngắn đến ngày đó và tự kết thúc khi tới ngày');
    const forward = kind === 'approve' && !extend;
    UI.modal({
      title: kind === 'approve' ? `Chấp nhận yêu cầu ${this.TYPE[r.type].toLowerCase()} – ${r.contractCode}` : `Từ chối yêu cầu – ${r.contractCode}`,
      submitText: kind === 'approve' ? (forward ? 'Chấp nhận & gửi quản trị viên' : 'Chấp nhận') : 'Từ chối',
      submitClass: kind === 'approve' ? 'btn-success' : 'btn-danger',
      body: `<div class="row g-3">
        <div class="col-12 small">${UI.esc(r.studentName)} (${UI.esc(r.studentCode)}): <i>${UI.esc(r.reason)}</i></div>
        ${dateField}
        ${UI.field(kind === 'approve' ? 'Ghi chú (không bắt buộc)' : 'Lý do từ chối', `<textarea name="note" class="form-control" rows="2" ${kind === 'reject' ? 'required' : ''}></textarea>`)}
        ${forward ? '<div class="col-12 small text-muted">Chấm dứt / hủy hợp đồng là thao tác khó đảo ngược: hệ thống tạo đề xuất để quản trị viên duyệt, sinh viên được báo ở từng bước.</div>' : ''}
      </div>`,
      onSubmit: async d => {
        await Http.post(`/api/contract-requests/${r.id}/${kind}`, { date: d.date || null, note: d.note || null });
        UI.toast(kind === 'reject' ? 'Đã từ chối yêu cầu' : forward ? 'Đã chuyển quản trị viên duyệt' : 'Đã xử lý yêu cầu');
        done();
      }
    });
  }
};
