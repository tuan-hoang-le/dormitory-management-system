package vn.edu.ktx.dms.contract;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ContractStatusJob {

    private final ContractService contractService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${app.zone}")
    public void run() {
        int changed = contractService.synchronizeStatuses();
        if (changed > 0) log.info("Đã cập nhật trạng thái {} hợp đồng", changed);
    }
}
