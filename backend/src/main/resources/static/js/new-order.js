/**
 * Interactive multi-document upload, preview, per-document printing options,
 * live cost calculation, and order summary confirmation for CampusPrint.
 */
(function () {
    const fileInput = document.getElementById("fileInput");
    const dropzone = document.getElementById("dropzone");
    const docsContainer = document.getElementById("docsContainer");
    const summaryPanel = document.getElementById("summaryPanel");
    const summaryBody = document.getElementById("summaryBody");
    const grandTotalEl = document.getElementById("grandTotal");
    const grandPagesEl = document.getElementById("grandPages");
    const confirmCheckbox = document.getElementById("confirmOrderCheck");
    const submitBtn = document.getElementById("submitOrderBtn");
    const orderForm = document.getElementById("newOrderForm");
    const specsJsonInput = document.getElementById("specsJsonInput");
    const previewModal = document.getElementById("previewModal");
    const previewBody = document.getElementById("previewBody");
    const previewTitle = document.getElementById("previewTitle");

    const pricing = window.CAMPUSPRINT_PRICING;
    const csrfToken = document.querySelector("meta[name='_csrf']")?.content || document.querySelector("input[name='_csrf']")?.value;

    // Stores { id, file, meta, spec }
    let items = [];
    let nextId = 1;

    dropzone.addEventListener("click", () => fileInput.click());
    dropzone.addEventListener("dragover", (e) => {
        e.preventDefault();
        dropzone.classList.add("dragover");
    });
    dropzone.addEventListener("dragleave", () => dropzone.classList.remove("dragover"));
    dropzone.addEventListener("drop", (e) => {
        e.preventDefault();
        dropzone.classList.remove("dragover");
        if (e.dataTransfer.files.length) handleFiles(e.dataTransfer.files);
    });
    fileInput.addEventListener("change", (e) => {
        if (e.target.files.length) handleFiles(e.target.files);
        fileInput.value = "";
    });

    async function handleFiles(fileList) {
        const formData = new FormData();
        const rawFiles = Array.from(fileList);
        rawFiles.forEach((f) => formData.append("files", f));

        const headers = {};
        if (csrfToken) headers["X-CSRF-TOKEN"] = csrfToken;

        try {
            const resp = await fetch("/student/orders/inspect-files", {
                method: "POST",
                headers,
                body: formData
            });
            const results = await resp.json();
            results.forEach((res, idx) => {
                if (!res.valid) {
                    alert(res.originalFilename + ": " + res.error);
                    return;
                }
                const file = rawFiles[idx];
                items.push({
                    id: nextId++,
                    file,
                    extension: res.extension,
                    sizeBytes: res.sizeBytes,
                    detectedPages: res.detectedPages,
                    spec: {
                        documentTitle: res.originalFilename.replace(/\.[^/.]+$/, ""),
                        copies: 1,
                        totalPages: res.detectedPages,
                        pageRange: "ALL",
                        printType: "BLACK_AND_WHITE",
                        paperSize: "A4",
                        printSide: "SINGLE_SIDE",
                        orientation: "PORTRAIT",
                        bindingType: "NONE",
                        additionalInstructions: ""
                    }
                });
            });
            render();
        } catch (err) {
            alert("Could not inspect uploaded files. Please try again.");
        }
    }

    function resolveBillablePages(totalPages, pageRange) {
        const safeTotal = Math.max(1, parseInt(totalPages, 10) || 1);
        const trimmed = (pageRange || "ALL").trim();
        if (!trimmed || trimmed.toUpperCase() === "ALL") return safeTotal;

        const set = new Set();
        const tokens = trimmed.split(",");
        for (const raw of tokens) {
            const t = raw.trim();
            if (!t) continue;
            if (t.includes("-")) {
                const parts = t.split("-");
                if (parts.length !== 2) return null;
                const a = parseInt(parts[0].trim(), 10);
                const b = parseInt(parts[1].trim(), 10);
                if (isNaN(a) || isNaN(b) || a < 1 || a > b || b > safeTotal) return null;
                for (let p = a; p <= b; p++) set.add(p);
            } else {
                const p = parseInt(t, 10);
                if (isNaN(p) || p < 1 || p > safeTotal) return null;
                set.add(p);
            }
        }
        return set.size > 0 ? set.size : null;
    }

    function computeLinePrice(spec) {
        const billable = resolveBillablePages(spec.totalPages, spec.pageRange);
        if (billable === null) return { valid: false, billablePages: 0, printCharge: 0, bindingCharge: 0, lineTotal: 0 };

        const copies = Math.max(1, parseInt(spec.copies, 10) || 1);
        let rate;
        let units;
        if (spec.printSide === "DOUBLE_SIDE") {
            rate = spec.printType === "COLOR" ? pricing.colorDouble : pricing.bwDouble;
            units = Math.ceil(billable / 2);
        } else {
            rate = spec.printType === "COLOR" ? pricing.colorSingle : pricing.bwSingle;
            units = billable;
        }
        if (spec.paperSize === "A3") {
            rate = rate * pricing.a3Multiplier;
        }
        const printCharge = rate * units * copies;
        let bindingPerCopy = 0;
        if (spec.bindingType === "SPIRAL") bindingPerCopy = pricing.spiralFee;
        if (spec.bindingType === "STAPLING") bindingPerCopy = pricing.staplingFee;
        const bindingCharge = bindingPerCopy * copies;
        return {
            valid: true,
            billablePages: billable,
            printCharge,
            bindingCharge,
            lineTotal: printCharge + bindingCharge
        };
    }

    function render() {
        docsContainer.innerHTML = "";
        if (items.length === 0) {
            summaryPanel.style.display = "none";
            submitBtn.disabled = true;
            return;
        }
        summaryPanel.style.display = "block";

        let grandTotal = 0;
        let grandPages = 0;
        let allValid = true;
        summaryBody.innerHTML = "";

        items.forEach((item, index) => {
            const calc = computeLinePrice(item.spec);
            if (!calc.valid) allValid = false;
            grandTotal += calc.lineTotal;
            grandPages += calc.billablePages * item.spec.copies;

            const card = document.createElement("div");
            card.className = "doc-spec-card";
            card.innerHTML = `
                <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:0.5rem; margin-bottom:0.85rem;">
                    <div>
                        <strong>#${index + 1} &mdash; ${escapeHtml(item.file.name)}</strong>
                        <span class="badge badge-info" style="margin-left:0.4rem;">.${item.extension.toUpperCase()}</span>
                        <span style="color:var(--text-muted); font-size:0.84rem; margin-left:0.4rem;">${(item.sizeBytes / 1024).toFixed(1)} KB</span>
                    </div>
                    <div style="display:flex; gap:0.45rem;">
                        <button type="button" class="btn btn-outline btn-sm" data-action="preview" data-id="${item.id}">Preview</button>
                        <button type="button" class="btn btn-outline btn-sm" data-action="replace" data-id="${item.id}">Replace</button>
                        <button type="button" class="btn btn-danger btn-sm" data-action="remove" data-id="${item.id}">Remove</button>
                    </div>
                </div>
                <div class="grid grid-4">
                    <div class="form-group">
                        <label class="form-label">Document Title</label>
                        <input type="text" class="form-control" data-field="documentTitle" data-id="${item.id}" value="${escapeHtml(item.spec.documentTitle)}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Copies</label>
                        <input type="number" min="1" max="500" class="form-control" data-field="copies" data-id="${item.id}" value="${item.spec.copies}" required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Total Pages ${item.extension === 'pdf' ? '(Auto-detected)' : ''}</label>
                        <input type="number" min="1" class="form-control" data-field="totalPages" data-id="${item.id}" value="${item.spec.totalPages}" ${item.extension === 'pdf' ? 'readonly' : ''} required>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Page Range (e.g. ALL or 1-5, 8)</label>
                        <input type="text" class="form-control" data-field="pageRange" data-id="${item.id}" value="${escapeHtml(item.spec.pageRange)}">
                    </div>
                    <div class="form-group">
                        <label class="form-label">Printing Type</label>
                        <select class="form-control" data-field="printType" data-id="${item.id}">
                            <option value="BLACK_AND_WHITE" ${item.spec.printType === 'BLACK_AND_WHITE' ? 'selected' : ''}>Black &amp; White</option>
                            <option value="COLOR" ${item.spec.printType === 'COLOR' ? 'selected' : ''}>Colour</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Paper Size</label>
                        <select class="form-control" data-field="paperSize" data-id="${item.id}">
                            <option value="A4" ${item.spec.paperSize === 'A4' ? 'selected' : ''}>A4</option>
                            <option value="A3" ${item.spec.paperSize === 'A3' ? 'selected' : ''}>A3 (${pricing.a3Multiplier}x)</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Printing Side</label>
                        <select class="form-control" data-field="printSide" data-id="${item.id}">
                            <option value="SINGLE_SIDE" ${item.spec.printSide === 'SINGLE_SIDE' ? 'selected' : ''}>Single Side</option>
                            <option value="DOUBLE_SIDE" ${item.spec.printSide === 'DOUBLE_SIDE' ? 'selected' : ''}>Double Side</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Orientation</label>
                        <select class="form-control" data-field="orientation" data-id="${item.id}">
                            <option value="PORTRAIT" ${item.spec.orientation === 'PORTRAIT' ? 'selected' : ''}>Portrait</option>
                            <option value="LANDSCAPE" ${item.spec.orientation === 'LANDSCAPE' ? 'selected' : ''}>Landscape</option>
                        </select>
                    </div>
                    <div class="form-group">
                        <label class="form-label">Binding</label>
                        <select class="form-control" data-field="bindingType" data-id="${item.id}">
                            <option value="NONE" ${item.spec.bindingType === 'NONE' ? 'selected' : ''}>No Binding</option>
                            <option value="STAPLING" ${item.spec.bindingType === 'STAPLING' ? 'selected' : ''}>Stapling (+Rs. ${pricing.staplingFee})</option>
                            <option value="SPIRAL" ${item.spec.bindingType === 'SPIRAL' ? 'selected' : ''}>Spiral Binding (+Rs. ${pricing.spiralFee})</option>
                        </select>
                    </div>
                    <div class="form-group" style="grid-column: span 3;">
                        <label class="form-label">Additional Instructions (optional)</label>
                        <input type="text" class="form-control" data-field="additionalInstructions" data-id="${item.id}" value="${escapeHtml(item.spec.additionalInstructions)}" placeholder="e.g. Print 2 slides per page, thick cover sheet">
                    </div>
                </div>
                <div style="text-align:right; font-weight:700; color:${calc.valid ? 'var(--primary-dark)' : 'var(--danger)'};">
                    ${calc.valid
                        ? `Billable Pages: ${calc.billablePages} &times; ${item.spec.copies} copies &nbsp;|&nbsp; Print: Rs. ${calc.printCharge.toFixed(2)} + Binding: Rs. ${calc.bindingCharge.toFixed(2)} = Line Total: Rs. ${calc.lineTotal.toFixed(2)}`
                        : 'Invalid page range! Use ALL or valid page numbers within 1-' + item.spec.totalPages}
                </div>
            `;
            docsContainer.appendChild(card);

            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td><strong>${escapeHtml(item.spec.documentTitle)}</strong><br><small style="color:var(--text-muted);">${escapeHtml(item.file.name)}</small></td>
                <td>${calc.billablePages} pgs &times; ${item.spec.copies}</td>
                <td>${item.spec.printType === 'COLOR' ? 'Colour' : 'B&W'}, ${item.spec.paperSize}, ${item.spec.printSide === 'DOUBLE_SIDE' ? 'Double' : 'Single'}, ${item.spec.orientation}</td>
                <td>${item.spec.bindingType}</td>
                <td><strong>Rs. ${calc.lineTotal.toFixed(2)}</strong></td>
            `;
            summaryBody.appendChild(tr);
        });

        grandPagesEl.textContent = grandPages;
        grandTotalEl.textContent = "Rs. " + grandTotal.toFixed(2);
        submitBtn.disabled = !(allValid && confirmCheckbox.checked && items.length > 0);
    }

    docsContainer.addEventListener("input", (e) => {
        const id = Number(e.target.dataset.id);
        const field = e.target.dataset.field;
        if (!id || !field) return;
        const item = items.find((x) => x.id === id);
        if (!item) return;
        item.spec[field] = (field === "copies" || field === "totalPages")
            ? Math.max(1, parseInt(e.target.value, 10) || 1)
            : e.target.value;
        updateTotalsAndSummaryOnly();
    });

    docsContainer.addEventListener("change", (e) => {
        if (e.target.tagName === "SELECT") {
            const id = Number(e.target.dataset.id);
            const field = e.target.dataset.field;
            const item = items.find((x) => x.id === id);
            if (item && field) {
                item.spec[field] = e.target.value;
                render();
            }
        }
    });

    function updateTotalsAndSummaryOnly() {
        let grandTotal = 0;
        let grandPages = 0;
        let allValid = true;
        summaryBody.innerHTML = "";
        items.forEach((item) => {
            const calc = computeLinePrice(item.spec);
            if (!calc.valid) allValid = false;
            grandTotal += calc.lineTotal;
            grandPages += calc.billablePages * item.spec.copies;

            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td><strong>${escapeHtml(item.spec.documentTitle)}</strong><br><small style="color:var(--text-muted);">${escapeHtml(item.file.name)}</small></td>
                <td>${calc.billablePages} pgs &times; ${item.spec.copies}</td>
                <td>${item.spec.printType === 'COLOR' ? 'Colour' : 'B&W'}, ${item.spec.paperSize}, ${item.spec.printSide === 'DOUBLE_SIDE' ? 'Double' : 'Single'}, ${item.spec.orientation}</td>
                <td>${item.spec.bindingType}</td>
                <td><strong>Rs. ${calc.lineTotal.toFixed(2)}</strong></td>
            `;
            summaryBody.appendChild(tr);
        });
        grandPagesEl.textContent = grandPages;
        grandTotalEl.textContent = "Rs. " + grandTotal.toFixed(2);
        submitBtn.disabled = !(allValid && confirmCheckbox.checked && items.length > 0);
    }

    docsContainer.addEventListener("click", (e) => {
        const btn = e.target.closest("button[data-action]");
        if (!btn) return;
        const id = Number(btn.dataset.id);
        const action = btn.dataset.action;
        const idx = items.findIndex((x) => x.id === id);
        if (idx < 0) return;

        if (action === "remove") {
            items.splice(idx, 1);
            render();
        } else if (action === "replace") {
            const picker = document.createElement("input");
            picker.type = "file";
            picker.accept = ".pdf,.doc,.docx,.ppt,.pptx,.jpg,.jpeg,.png";
            picker.onchange = async () => {
                if (!picker.files.length) return;
                const oldSpec = items[idx].spec;
                items.splice(idx, 1);
                await handleFiles(picker.files);
                if (items.length) {
                    const last = items[items.length - 1];
                    last.spec.copies = oldSpec.copies;
                    last.spec.printType = oldSpec.printType;
                    last.spec.paperSize = oldSpec.paperSize;
                    last.spec.printSide = oldSpec.printSide;
                    last.spec.orientation = oldSpec.orientation;
                    last.spec.bindingType = oldSpec.bindingType;
                    render();
                }
            };
            picker.click();
        } else if (action === "preview") {
            openPreview(items[idx]);
        }
    });

    function openPreview(item) {
        previewTitle.textContent = item.file.name;
        previewBody.innerHTML = "";
        const url = URL.createObjectURL(item.file);
        if (item.extension === "pdf") {
            previewBody.innerHTML = `<iframe src="${url}" style="width:100%; height:480px; border:none; border-radius:8px;"></iframe>`;
        } else if (["jpg", "jpeg", "png"].includes(item.extension)) {
            previewBody.innerHTML = `<img src="${url}" alt="Preview" style="max-width:100%; max-height:480px; border-radius:8px; display:block; margin:0 auto;">`;
        } else {
            previewBody.innerHTML = `<div class="alert alert-info">Browser inline preview is available for PDF and image files. Office file <strong>${escapeHtml(item.file.name)}</strong> (${item.detectedPages} estimated pages) is validated and ready for printing.</div>`;
        }
        previewModal.style.display = "flex";
    }

    document.getElementById("closePreviewBtn").addEventListener("click", () => {
        previewModal.style.display = "none";
        previewBody.innerHTML = "";
    });

    confirmCheckbox.addEventListener("change", () => updateTotalsAndSummaryOnly());

    orderForm.addEventListener("submit", (e) => {
        if (items.length === 0) {
            e.preventDefault();
            alert("Please upload at least one document.");
            return;
        }
        const dt = new DataTransfer();
        const specs = [];
        items.forEach((item) => {
            dt.items.add(item.file);
            specs.push(item.spec);
        });
        fileInput.files = dt.files;
        specsJsonInput.value = JSON.stringify(specs);
    });

    function escapeHtml(str) {
        return String(str || "").replace(/[&<>"']/g, (m) => ({
            "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#39;"
        })[m]);
    }
})();
