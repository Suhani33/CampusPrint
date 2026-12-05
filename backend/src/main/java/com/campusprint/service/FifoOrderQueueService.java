package com.campusprint.service;

import com.campusprint.dto.QueuedOrderDto;
import com.campusprint.model.entity.PrintOrder;
import com.campusprint.model.enums.OrderStatus;
import com.campusprint.repository.PrintOrderRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Manages the First-In, First-Out (FIFO) print queue using java.util.Queue
 * synchronized with persistent submission timestamps.
 */
@Service
public class FifoOrderQueueService {

    private static final Set<OrderStatus> QUEUE_STATUSES = Set.of(
            OrderStatus.PAYMENT_CONFIRMED,
            OrderStatus.ORDER_ACCEPTED,
            OrderStatus.WAITING_IN_QUEUE
    );

    private final PrintOrderRepository orderRepository;
    private final Queue<QueuedOrderDto> fifoQueue = new ConcurrentLinkedQueue<>();

    public FifoOrderQueueService(PrintOrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @PostConstruct
    @Transactional(readOnly = true)
    public synchronized void rebuildQueue() {
        fifoQueue.clear();
        List<PrintOrder> pending = orderRepository.findByStatusInOrderBySubmittedAtAscIdAsc(QUEUE_STATUSES);
        int position = 1;
        for (PrintOrder order : pending) {
            fifoQueue.offer(new QueuedOrderDto(
                    position++,
                    order.getId(),
                    order.getOrderCode(),
                    order.getStudent().getFullName(),
                    order.getStudent().getUsn(),
                    order.getStudent().getDepartment(),
                    order.getTotalPages(),
                    order.getTotalAmount(),
                    order.getStatus(),
                    order.getPaymentStatus(),
                    order.getSubmittedAt()
            ));
        }
    }

    public synchronized List<QueuedOrderDto> getPendingQueue() {
        rebuildQueue();
        return Collections.unmodifiableList(new ArrayList<>(fifoQueue));
    }

    public synchronized Optional<QueuedOrderDto> peekNextOrder() {
        rebuildQueue();
        return Optional.ofNullable(fifoQueue.peek());
    }

    public synchronized int getQueuePosition(Long orderId) {
        rebuildQueue();
        for (QueuedOrderDto item : fifoQueue) {
            if (item.orderId().equals(orderId)) {
                return item.queuePosition();
            }
        }
        return -1;
    }
}
