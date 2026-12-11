package vn.edu.ktx.dms.room;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.ktx.dms.domain.AssignmentStatus;
import vn.edu.ktx.dms.domain.Room;
import vn.edu.ktx.dms.domain.RoomStatus;
import vn.edu.ktx.dms.repository.RoomAssignmentRepository;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RoomOccupancyService {

    private final RoomAssignmentRepository assignmentRepository;

    @Transactional(readOnly = true)
    public Map<Long, Long> activeCountByRoom() {
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : assignmentRepository.countActiveGroupedByRoom()) {
            result.put((Long) row[0], (Long) row[1]);
        }
        return result;
    }

    @Transactional
    public void refreshStatus(Room room) {
        if (room.getStatus() == RoomStatus.MAINTENANCE || room.getStatus() == RoomStatus.INACTIVE) return;
        long occupied = assignmentRepository.countByRoomIdAndStatus(room.getId(), AssignmentStatus.ACTIVE);
        room.setStatus(occupied > 0 ? RoomStatus.OCCUPIED : RoomStatus.EMPTY);
    }
}
