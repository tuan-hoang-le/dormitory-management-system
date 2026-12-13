package vn.edu.ktx.dms.config;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.config.RoomTypePriceService.*;

import java.util.List;

/** Giá thuê theo loại phòng: mọi người xem, chỉ quản trị viên chỉnh. */
@RestController
@RequestMapping("/api/room-types")
@RequiredArgsConstructor
public class RoomTypePriceController {

    private final RoomTypePriceService service;

    @GetMapping
    public List<RoomTypePrice> list() {
        return service.list();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public RoomTypePrice save(@Valid @RequestBody PriceRequest body) {
        return service.save(body);
    }

    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@RequestParam String roomType) {
        service.delete(roomType);
    }
}
