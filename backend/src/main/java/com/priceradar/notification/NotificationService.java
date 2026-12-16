package com.priceradar.notification;

import com.priceradar.entity.*;
import com.priceradar.notification.PriceAlertEmailBuilder.AlertData;
import com.priceradar.repository.NotificationRepository;
import com.priceradar.repository.ProductRepository;
import com.priceradar.service.CheckOutcome;
import com.priceradar.service.CheckOutcome.PriceChange;
import com.priceradar.util.Money;
import com.priceradar.util.Sanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras de geração e envio de alertas.
 * <ul>
 *   <li>PRICE_DROP: preço atual menor que o último preço válido (respeitando o % mínimo do usuário);</li>
 *   <li>TARGET_REACHED: preço atual ≤ preço-alvo, uma vez por "travessia" do alvo;</li>
 *   <li>Se as duas condições ocorrerem na mesma coleta, apenas TARGET_REACHED é enviado;</li>
 *   <li>Duplicidade é impedida por chave única (dedup_key) ligada ao registro de histórico.</li>
 * </ul>
 * A notificação é gravada como PENDING antes do envio; o resultado (SENT/FAILED + erro) é persistido depois.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    public static final int MAX_ATTEMPTS = 3;

    private final NotificationRepository notificationRepository;
    private final ProductRepository productRepository;
    private final EmailSender emailSender;
    private final PriceAlertEmailBuilder emailBuilder;
    private final TransactionTemplate tx;

    public NotificationService(NotificationRepository notificationRepository,
                               ProductRepository productRepository,
                               EmailSender emailSender,
                               PriceAlertEmailBuilder emailBuilder,
                               PlatformTransactionManager transactionManager) {
        this.notificationRepository = notificationRepository;
        this.productRepository = productRepository;
        this.emailSender = emailSender;
        this.emailBuilder = emailBuilder;
        this.tx = new TransactionTemplate(transactionManager);
    }

    /** Avalia o resultado de uma coleta, grava as notificações necessárias e as envia. */
    public int processOutcome(CheckOutcome outcome) {
        if (!outcome.success() || outcome.currentPrice() == null || outcome.historyId() == null) {
            return 0;
        }
        List<Long> created;
        try {
            created = tx.execute(status -> createFor(outcome));
        } catch (DataIntegrityViolationException duplicate) {
            log.info("Notificação duplicada ignorada productId={} historyId={}", outcome.productId(), outcome.historyId());
            return 0;
        }
        if (created == null) {
            return 0;
        }
        created.forEach(this::deliver);
        return created.size();
    }

    List<Long> createFor(CheckOutcome outcome) {
        Product product = productRepository.findByIdForUpdate(outcome.productId()).orElse(null);
        if (product == null) {
            return List.of();
        }
        User user = product.getUser();
        BigDecimal current = outcome.currentPrice();
        BigDecimal target = product.getTargetPrice();
        List<Long> ids = new ArrayList<>();

        boolean targetReached = target != null && current.compareTo(target) <= 0;
        if (target != null && !targetReached && !product.isTargetAlertArmed()) {
            product.setTargetAlertArmed(true); // voltou a ficar acima do alvo: rearma
        }

        if (targetReached && product.isTargetAlertArmed() && user.isNotifyTargetReached()) {
            product.setTargetAlertArmed(false);
            addIfCreated(ids, create(user, product, outcome, NotificationType.TARGET_REACHED));
            return ids;
        }
        if (targetReached) {
            product.setTargetAlertArmed(false);
        }

        if (outcome.change() == PriceChange.DROP && user.isNotifyPriceDrop()) {
            BigDecimal drop = Money.dropPercent(outcome.previousPrice(), current);
            BigDecimal min = user.getMinDropPercent() == null ? BigDecimal.ZERO : user.getMinDropPercent();
            if (drop != null && drop.compareTo(min) >= 0) {
                addIfCreated(ids, create(user, product, outcome, NotificationType.PRICE_DROP));
            }
        }
        return ids;
    }

    private static void addIfCreated(List<Long> ids, Long id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private Long create(User user, Product product, CheckOutcome outcome, NotificationType type) {
        String dedupKey = type.name() + ":" + product.getId() + ":" + outcome.historyId();
        if (notificationRepository.existsByDedupKey(dedupKey)) {
            return null;
        }
        Notification n = new Notification();
        n.setUser(user);
        n.setProduct(product);
        n.setPriceHistoryId(outcome.historyId());
        n.setPreviousPrice(outcome.previousPrice());
        n.setCurrentPrice(outcome.currentPrice());
        n.setNotificationType(type);
        n.setDeliveryStatus(DeliveryStatus.PENDING);
        n.setDedupKey(dedupKey);
        notificationRepository.saveAndFlush(n);
        log.info("Notificação {} criada id={} productId={}", type, n.getId(), product.getId());
        return n.getId();
    }

    /** Envia uma notificação PENDING/FAILED e grava o resultado. Nunca propaga exceção. */
    public void deliver(Long notificationId) {
        if (notificationId == null) {
            return;
        }
        AlertData data = tx.execute(status -> notificationRepository.findById(notificationId)
                .filter(n -> n.getDeliveryStatus() != DeliveryStatus.SENT)
                .map(n -> {
                    Product p = n.getProduct();
                    return new AlertData(n.getUser().alertEmail(), n.getNotificationType(), p.getId(), p.getName(),
                            p.getImageUrl(), p.getStore(), p.getUrl(), p.getCurrency(), n.getPreviousPrice(),
                            n.getCurrentPrice(), p.getTargetPrice(), n.getCreatedAt());
                })
                .orElse(null));
        if (data == null) {
            return;
        }

        String error = null;
        try {
            emailSender.send(emailBuilder.build(data));
        } catch (EmailDeliveryException e) {
            error = e.getMessage();
        } catch (RuntimeException e) {
            error = "Erro inesperado no envio: " + e.getClass().getSimpleName();
            log.error("Erro inesperado ao enviar notificação id={}", notificationId, e);
        }

        final String finalError = error;
        tx.executeWithoutResult(status -> notificationRepository.findById(notificationId).ifPresent(n -> {
            n.setAttempts(n.getAttempts() + 1);
            if (finalError == null) {
                n.setDeliveryStatus(DeliveryStatus.SENT);
                n.setSentAt(Instant.now());
                n.setErrorMessage(null);
            } else {
                n.setDeliveryStatus(DeliveryStatus.FAILED);
                n.setErrorMessage(Sanitizer.truncate(finalError, 1000));
            }
        }));
        if (finalError != null) {
            log.warn("Falha no envio da notificação id={}: {}", notificationId, finalError);
        }
    }

    /** Reenvia notificações que falharam (limite de {@value #MAX_ATTEMPTS} tentativas). */
    public int retryFailed() {
        List<Long> ids = notificationRepository.findIdsForRetry(DeliveryStatus.FAILED, MAX_ATTEMPTS);
        ids.forEach(this::deliver);
        return ids.size();
    }
}
