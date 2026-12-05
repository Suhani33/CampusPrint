/**
 * Polls order status every 10 seconds on the student order tracking page.
 */
(function () {
    const trackerRoot = document.getElementById("orderTrackerRoot");
    if (!trackerRoot) return;
    const orderId = trackerRoot.dataset.orderId;
    const initialHistoryCount = Number(trackerRoot.dataset.historyCount || "0");
    const statusBadge = document.getElementById("liveStatusLabel");
    const queueBadge = document.getElementById("liveQueuePosition");

    setInterval(async () => {
        try {
            const resp = await fetch(`/student/orders/${orderId}/status-poll`);
            if (!resp.ok) return;
            const data = await resp.json();
            if (statusBadge) statusBadge.textContent = data.statusLabel;
            if (queueBadge) {
                queueBadge.textContent = data.queuePosition > 0
                    ? `Queue Position: #${data.queuePosition}`
                    : "Not in pending queue";
            }
            if (data.historyCount !== initialHistoryCount) {
                window.location.reload();
            }
        } catch (_) {
            // Silently retry next interval
        }
    }, 10000);
})();
