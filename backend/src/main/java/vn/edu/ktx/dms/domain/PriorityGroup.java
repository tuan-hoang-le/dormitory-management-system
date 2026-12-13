package vn.edu.ktx.dms.domain;

/**
 * Diện ưu tiên xét duyệt chỗ ở theo quy định ký túc xá (thứ tự ưu tiên giảm dần theo {@link #rank()}).
 */
public enum PriorityGroup {
    CHINH_SACH("Anh hùng LLVT/lao động, thương binh, bệnh binh, HSSV khuyết tật"),
    CON_NGUOI_CO_CONG("Con liệt sĩ, con thương binh, bệnh binh, con người có công"),
    VUNG_KHO_KHAN("Hộ khẩu vùng cao, vùng kinh tế – xã hội đặc biệt khó khăn"),
    DAN_TOC_THIEU_SO("Có cha hoặc mẹ là người dân tộc thiểu số"),
    MO_COI("Mồ côi cả cha và mẹ"),
    HO_NGHEO("Con hộ nghèo, cận nghèo"),
    DOI_XUNG_KICH("Thành viên Đội thanh niên xung kích KTX");

    private final String label;

    PriorityGroup(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 1 = ưu tiên cao nhất. */
    public int rank() {
        return ordinal() + 1;
    }

    /** Thứ tự xét duyệt: diện ưu tiên trước, không thuộc diện nào xếp cuối. */
    public static int rankOf(PriorityGroup g) {
        return g == null ? Integer.MAX_VALUE : g.rank();
    }
}
