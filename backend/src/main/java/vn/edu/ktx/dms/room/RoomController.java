package vn.edu.ktx.dms.room;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.edu.ktx.dms.domain.RoomStatus;
import vn.edu.ktx.dms.room.RoomDtos.*;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @GetMapping
    public List<RoomResponse> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) String roomType,
                                   @RequestParam(required = false) Integer floor,
                                   @RequestParam(required = false) RoomStatus status,
                                   @RequestParam(required = false) Integer minFree) {
        return roomService.list(q, roomType, floor, status, minFree);
    }

    /** Danh sách phân đoạn cho bảng tải dần (mọi vai trò; phạm vi như GET /api/rooms). */
    @GetMapping("/page")
    public vn.edu.ktx.dms.common.PageResult<RoomResponse> page(@RequestParam(required = false) String q,
                                                              @RequestParam(required = false) String building,
                                                              @RequestParam(required = false) String roomType,
                                                              @RequestParam(required = false) Integer floor,
                                                              @RequestParam(required = false) RoomStatus status,
                                                              @RequestParam(defaultValue = "false") boolean availableOnly,
                                                              @RequestParam(defaultValue = "0") int offset,
                                                              @RequestParam(defaultValue = "40") int limit) {
        return roomService.page(q, building, roomType, floor, status, availableOnly, offset, limit);
    }

    @GetMapping("/available")
    public List<RoomResponse> available(@RequestParam(required = false) String q,
                                        @RequestParam(required = false) String roomType,
                                        @RequestParam(required = false) Integer floor,
                                        @RequestParam(required = false) Integer minFree) {
        return roomService.listAvailable(q, roomType, floor, minFree);
    }

    @GetMapping("/{id}")
    public RoomDetail detail(@PathVariable Long id) {
        return roomService.detail(id);
    }

    @GetMapping("/{id}/availability")
    public AvailabilityResponse availability(@PathVariable Long id) {
        return roomService.checkAvailability(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RoomResponse create(@Valid @RequestBody RoomRequest req) {
        return roomService.create(req);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RoomResponse update(@PathVariable Long id, @Valid @RequestBody RoomRequest req) {
        return roomService.update(id, req);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public RoomResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return roomService.changeStatus(id, req.status());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF','ADMIN')")
    public DeleteResult delete(@PathVariable Long id) {
        return roomService.delete(id);
    }
}
