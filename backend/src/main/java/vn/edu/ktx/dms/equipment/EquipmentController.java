package vn.edu.ktx.dms.equipment;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.equipment.EquipmentService.*;

import java.util.List;

/** Quản lý thiết bị: nhân viên thao tác, sinh viên xem thiết bị phòng mình, quản trị viên theo dõi. */
@RestController
@RequestMapping("/api/equipment")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService service;

    @GetMapping
    public List<EquipmentResponse> list(@RequestParam(required = false) Long roomId,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String q) {
        return service.list(roomId, status, q);
    }

    /** Đoạn danh sách thiết bị cho bảng tải dần. */
    @GetMapping("/page")
    public vn.edu.ktx.dms.common.PageResult<EquipmentResponse> page(@RequestParam(required = false) Long roomId,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") int offset,
                                        @RequestParam(defaultValue = "40") int limit) {
        var all = service.list(roomId, null, q);
        java.math.BigDecimal value = all.stream().filter(e -> !"LIQUIDATED".equals(e.status()))
                .map(EquipmentResponse::totalValue).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        long qty = all.stream().filter(e -> !"LIQUIDATED".equals(e.status())).mapToLong(EquipmentResponse::quantity).sum();
        return vn.edu.ktx.dms.common.PageResult.byStatus(all, EquipmentResponse::status, status, offset, limit, java.util.Map.of("totalValue", value, "quantity", qty));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('STAFF')")
    public EquipmentResponse create(@Valid @RequestBody EquipmentRequest body) {
        return service.create(body);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public EquipmentResponse update(@PathVariable Long id, @Valid @RequestBody EquipmentRequest body) {
        return service.update(id, body);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasRole('STAFF')")
    public EquipmentResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest body) {
        return service.changeStatus(id, body);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('STAFF')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
