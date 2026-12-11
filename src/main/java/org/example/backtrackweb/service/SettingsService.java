package org.example.backtrackweb.service;

import org.example.backtrackweb.entity.BusinessSettings;
import org.example.backtrackweb.repository.BusinessSettingsRepository;
import org.example.backtrackweb.sync.service.ChangeFeedService;
import org.example.backtrackweb.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * Reads and saves the settings row of the current business, creating sensible
 * defaults the first time that business runs.
 */
@Service
public class SettingsService {

    private final BusinessSettingsRepository repository;
    private final ChangeFeedService changeFeedService;

    public SettingsService(BusinessSettingsRepository repository, ChangeFeedService changeFeedService) {
        this.repository = repository;
        this.changeFeedService = changeFeedService;
    }

    @Transactional
    public BusinessSettings get() {
        Long businessId = TenantContext.require();
        return repository.findByBusinessId(businessId)
                .orElseGet(() -> repository.save(new BusinessSettings()));
    }

    @Transactional
    public BusinessSettings save(BusinessSettings form) {
        BusinessSettings current = get();
        current.setBusinessName(trimOrDefault(form.getBusinessName(), "My Business"));
        current.setAddress(form.getAddress());
        current.setContactNumber(form.getContactNumber());
        current.setEmail(form.getEmail());
        current.setCurrency(trimOrDefault(form.getCurrency(), "PHP"));
        current.setLogoUrl(trimOrDefault(form.getLogoUrl(), "/images/logo-mark.png"));
        current.setReceiptFooter(form.getReceiptFooter());
        current.setDefaultMinStockLevel(Math.max(0, form.getDefaultMinStockLevel()));
        BusinessSettings saved = repository.save(current);
        publish(saved);
        return saved;
    }

    /**
     * Records the settings change for every device of this business.
     *
     * <p>The entry is remembered here and described when the transaction
     * flushes, so a device always receives the settings as they are after the
     * save. Only a save publishes: creating the defaults the first time a
     * business runs is not a change a device has to be told about.
     */
    private void publish(BusinessSettings settings) {
        changeFeedService.record(TenantContext.require(), ChangeFeedService.SETTINGS,
                settings.getUuid(), ChangeFeedService.UPSERT);
    }

    private String trimOrDefault(String value, String fallback) {
        return Objects.requireNonNullElse(value, "").isBlank() ? fallback : value.trim();
    }
}
