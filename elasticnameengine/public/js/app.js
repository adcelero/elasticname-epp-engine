// Adcelero 2.0 - Frontend Application Logic & Bulk Transfer Calculator (Play Framework Assets)

document.addEventListener('DOMContentLoaded', () => {
    // TLD Selection State
    let selectedTld = '.pl';

    // Pricing Registry (Standard & Klub PRO)
    const tldPricing = {
        '.pl': { reg: 19.90, renew: 59.00, proReg: 15.00, proRenew: 50.00 },
        '.com.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.net.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.org.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.biz.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.info.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.waw.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.sklep.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.shop.pl': { reg: 19.90, renew: 39.00, proReg: 15.00, proRenew: 30.00 },
        '.com': { reg: 49.00, renew: 59.00, proReg: 49.00, proRenew: 59.00 }
    };

    // Provider Pricing Comparison Table (PLN Gross/Net)
    const providerPrices = {
        nazwa: 249.00,
        home: 189.00,
        cyberfolks: 169.00
    };

    // Helper: Format price in Polish standard (19,90 zł)
    function formatPLN(amount) {
        if (isNaN(amount) || amount === null) return '0,00 zł';
        return Number(amount).toFixed(2).replace('.', ',') + ' zł';
    }

    // DOM Elements - Search
    const domainInput = document.getElementById('domainInput');
    const tldSuffix = document.getElementById('tldSuffix');
    const tldBadges = document.querySelectorAll('.tld-badge, .tld-badge-v2');
    const searchForm = document.getElementById('domainSearchForm');
    const searchResults = document.getElementById('searchResults');
    const searchValidationError = document.getElementById('searchValidationError');

    // DOM Elements - Modal
    const cartModal = document.getElementById('cartModal');
    const modalTitle = document.getElementById('modalTitle');
    const btnCloseCart = document.getElementById('btnCloseCart');
    const cartModalBody = document.getElementById('cartModalBody');

    // DOM Elements - Bulk Transfer
    const bulkTextarea = document.getElementById('bulkDomainTextarea');
    const providerRadios = document.querySelectorAll('input[name="currentProvider"]');
    const domainCountDisplay = document.getElementById('domainCountDisplay');
    const oldCostDisplay = document.getElementById('oldCostDisplay');
    const newCostDisplay = document.getElementById('newCostDisplay');
    const savingsAmountDisplay = document.getElementById('savingsAmountDisplay');
    const btnStartBulkTransfer = document.getElementById('btnStartBulkTransfer');
    const bulkErrorHint = document.getElementById('bulkErrorHint');

    // TLD Badge Click Handling
    tldBadges.forEach(badge => {
        badge.addEventListener('click', () => {
            tldBadges.forEach(b => b.classList.remove('active'));
            badge.classList.add('active');
            selectedTld = badge.getAttribute('data-tld') || '.pl';
            if (tldSuffix) tldSuffix.textContent = selectedTld;

            if (domainInput && domainInput.value.trim().length > 1) {
                validateAndSearch();
            }
        });
    });

    // Table Select TLD Buttons
    document.querySelectorAll('.select-tld').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const tld = e.currentTarget.getAttribute('data-tld');
            const targetBadge = document.querySelector(`.tld-badge[data-tld="${tld}"], .tld-badge-v2[data-tld="${tld}"]`);
            if (targetBadge) {
                targetBadge.click();
            } else {
                selectedTld = tld;
                if (tldSuffix) tldSuffix.textContent = tld;
            }
            window.scrollTo({ top: 0, behavior: 'smooth' });
            if (domainInput) domainInput.focus();
        });
    });

    // Helper: Show Search Validation Error
    function showSearchError(msg) {
        if (searchValidationError) {
            searchValidationError.textContent = msg;
            searchValidationError.classList.remove('hidden');
        }
        if (searchResults) {
            searchResults.classList.add('hidden');
        }
    }

    // Helper: Clear Search Error
    function clearSearchError() {
        if (searchValidationError) {
            searchValidationError.textContent = '';
            searchValidationError.classList.add('hidden');
        }
    }

    // Validate and trigger search
    function validateAndSearch() {
        if (!domainInput) return;
        const raw = domainInput.value.trim();

        if (!raw) {
            showSearchError('Wprowadź nazwę domeny do sprawdzenia.');
            domainInput.focus();
            return;
        }

        // Domain name format validation: letters, digits, hyphens, dots, IDN
        const sanitized = raw.toLowerCase().replace(/^(https?:\/\/)?(www\.)?/, '');
        const namePart = sanitized.includes('.') ? sanitized.split('.')[0] : sanitized;

        // Validation pattern: 1-63 chars, alphanumeric with hyphens, not starting/ending with hyphen
        const validNamePattern = /^[a-z0-9\u00a1-\uffff]([a-z0-9\u00a1-\uffff\-]{0,61}[a-z0-9\u00a1-\uffff])?$/i;

        if (!validNamePattern.test(namePart)) {
            showSearchError('Wprowadź prawidłową nazwę domeny (dozwolone litery, cyfry i myślnik, bez spacji i znaków specjalnych).');
            domainInput.focus();
            return;
        }

        clearSearchError();
        performDomainSearch(namePart);
    }

    // Search Form Submission - ALWAYS PREVENT DEFAULT
    if (searchForm) {
        searchForm.addEventListener('submit', (e) => {
            e.preventDefault(); // ZAWSZE zapobiega natywnemu POST i wyjściu do legacy szablonu
            validateAndSearch();
        });
    }

    if (domainInput) {
        domainInput.addEventListener('input', () => {
            if (searchValidationError && !searchValidationError.classList.contains('hidden')) {
                clearSearchError();
            }
        });
    }

    // Perform Domain Search (API call with NASK check)
    async function performDomainSearch(cleanName) {
        const fullDomain = `${cleanName}${selectedTld}`;
        if (!searchResults) return;

        searchResults.classList.remove('hidden');
        searchResults.innerHTML = `
            <div class="result-row">
                <div>
                    <div class="domain-name-res">${fullDomain}</div>
                    <div style="color: var(--text-muted); font-size: 0.9rem; margin-top: 4px;">Sprawdzanie w rejestrze NASK EPP...</div>
                </div>
                <div class="status-tag" style="background: rgba(255,255,255,0.05); color: var(--text-muted);">Szukam...</div>
            </div>
        `;

        try {
            const response = await fetch('/web-domain/check', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ domain: fullDomain })
            });

            if (response.ok) {
                const data = await response.json();
                if (data.success === false) {
                    renderRegistryError(fullDomain, data.msg);
                    return;
                }
                const defaultPricing = tldPricing[selectedTld] || { reg: 19.90, renew: 59.00 };
                const regPrice = data.priceRegistration !== undefined ? data.priceRegistration : defaultPricing.reg;
                const renewPrice = data.priceRenewal !== undefined ? data.priceRenewal : defaultPricing.renew;
                renderSearchResult(fullDomain, data.available, regPrice, renewPrice);
            } else {
                const errData = await response.json().catch(() => ({}));
                if (response.status === 400 && errData.msg && errData.msg.includes('prawidłową')) {
                    showSearchError(errData.msg);
                } else {
                    renderRegistryError(fullDomain, errData.msg);
                }
            }
        } catch (err) {
            renderRegistryError(fullDomain);
        }
    }

    // Render Registry Error UI
    function renderRegistryError(domain, msg) {
        if (!searchResults) return;
        const errorText = msg || '⚠️ Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę.';
        const formattedMsg = errorText.startsWith('⚠️') ? errorText : `⚠️ ${errorText}`;
        searchResults.innerHTML = `
            <div class="result-row" style="border-left: 4px solid #f59e0b; padding-left: 16px;">
                <div>
                    <div class="domain-name-res" style="color: #f59e0b;">${domain}</div>
                    <div style="color: var(--text-muted); font-size: 0.9rem; margin-top: 4px;">${formattedMsg}</div>
                </div>
                <div style="display: flex; align-items: center; gap: 12px;">
                    <span class="status-tag" style="background: rgba(245, 158, 11, 0.15); color: #f59e0b; border: 1px solid rgba(245, 158, 11, 0.3);">⚠️ Niedostępny</span>
                    <button type="button" class="btn btn-sm btn-outline" onclick="document.getElementById('domainSearchForm').dispatchEvent(new Event('submit'))">Spróbuj ponownie</button>
                </div>
            </div>
        `;
    }

    // Render Search Result UI
    function renderSearchResult(domain, available, regPrice, renewPrice) {
        if (!searchResults) return;

        if (available) {
            searchResults.innerHTML = `
                <div class="result-row">
                    <div>
                        <div class="domain-name-res" style="color: var(--primary-cyan);">${domain}</div>
                        <div class="result-prices">
                            <span>Rejestracja (1 rok): <strong class="price-value">${formatPLN(regPrice)}</strong> <small style="opacity: 0.7;">netto</small></span>
                            <span>Odnowienie: <strong class="price-value">${formatPLN(renewPrice)}/rok</strong> <small style="opacity: 0.7;">netto</small></span>
                        </div>
                    </div>
                    <div style="display: flex; align-items: center; gap: 12px; flex-wrap: wrap;">
                        <span class="status-tag status-available">✓ Dostępna</span>
                        <button type="button" class="btn btn-primary" id="btnRegisterNow">Rejestruj teraz</button>
                    </div>
                </div>
            `;
            const btnRegisterNow = document.getElementById('btnRegisterNow');
            if (btnRegisterNow) {
                btnRegisterNow.addEventListener('click', () => {
                    openCartModal(domain, regPrice, renewPrice);
                });
            }
        } else {
            searchResults.innerHTML = `
                <div class="result-row">
                    <div>
                        <div class="domain-name-res" style="color: #ef4444;">${domain}</div>
                        <div style="color: var(--text-muted); font-size: 0.9rem; margin-top: 4px;">Ta domena jest już zajęta w rejestrze.</div>
                    </div>
                    <div style="display: flex; align-items: center; gap: 12px;">
                        <span class="status-tag status-taken">✕ Zajęta</span>
                        <button type="button" class="btn btn-sm btn-outline" onclick="window.location.hash='kalkulator-transferu'">Masz tę domenę? Przenieś za 0 zł</button>
                    </div>
                </div>
            `;
        }
    }

    // =========================================================================
    // BULK TRANSFER SAVINGS CALCULATOR LOGIC
    // =========================================================================
    function calculateBulkSavings() {
        const rawText = bulkTextarea ? bulkTextarea.value.trim() : '';
        const lines = rawText ? rawText.split(/[\n,;]+/).map(s => s.trim()).filter(s => s.length > 0) : [];
        const count = Math.max(lines.length, 1);

        let selectedProvider = 'nazwa';
        providerRadios.forEach(r => {
            if (r.checked) selectedProvider = r.value;
        });

        const oldPricePerDomain = providerPrices[selectedProvider] || 249.00;
        const newPricePerDomain = count > 20 ? 50.00 : 59.00; // Adcelero .PL: 59.00 Standard, 50.00 Klub PRO (> 20 domen)

        const totalOld = count * oldPricePerDomain;
        const totalNew = count * newPricePerDomain;
        const totalSavings = totalOld - totalNew;

        let domainGrammar = 'domen';
        if (count === 1) domainGrammar = 'domena';
        else if (count >= 2 && count <= 4) domainGrammar = 'domeny';

        if (domainCountDisplay) domainCountDisplay.textContent = `${count} ${domainGrammar}`;
        if (oldCostDisplay) oldCostDisplay.textContent = `${formatPLN(totalOld)} / rok`;
        if (newCostDisplay) {
            if (count > 20) {
                newCostDisplay.innerHTML = `${formatPLN(totalNew)} / rok <small style="color: var(--primary-cyan); font-weight: normal; font-size: 0.85rem;">(Hurt PRO: 50 zł/szt)</small>`;
            } else {
                newCostDisplay.textContent = `${formatPLN(totalNew)} / rok`;
            }
        }
        if (savingsAmountDisplay) savingsAmountDisplay.textContent = `${formatPLN(totalSavings)} netto / rok`;
    }

    if (bulkTextarea) {
        bulkTextarea.addEventListener('input', () => {
            if (bulkErrorHint && !bulkErrorHint.classList.contains('hidden')) {
                bulkErrorHint.classList.add('hidden');
                bulkErrorHint.textContent = '';
            }
            calculateBulkSavings();
        });
    }

    providerRadios.forEach(r => {
        r.addEventListener('change', calculateBulkSavings);
    });

    if (btnStartBulkTransfer) {
        btnStartBulkTransfer.addEventListener('click', () => {
            const rawText = bulkTextarea ? bulkTextarea.value.trim() : '';
            const lines = rawText ? rawText.split(/[\n,;]+/).map(s => s.trim()).filter(s => s.length > 0) : [];
            
            if (lines.length === 0) {
                if (bulkErrorHint) {
                    bulkErrorHint.textContent = 'Wprowadź lub wklej przynajmniej jedną nazwę domeny w powyższym polu.';
                    bulkErrorHint.classList.remove('hidden');
                }
                if (bulkTextarea) bulkTextarea.focus();
                return;
            }

            openBulkTransferModal(lines);
        });
    }

    // Open Bulk Transfer Modal Window
    window.openBulkTransferModal = function(domains) {
        if (!cartModalBody || !cartModal) return;

        if (modalTitle) modalTitle.textContent = 'Transfer Masowy Domen';

        cartModalBody.innerHTML = `
            <div style="margin-bottom: 20px;">
                <div style="font-size: 0.85rem; color: var(--text-muted);">Liczba domen do bezpłatnego transferu:</div>
                <div style="font-size: 1.4rem; font-weight: 700; font-family: var(--font-heading); color: var(--primary-cyan);">${domains.length} domen .PL</div>
            </div>

            <div style="max-height: 140px; overflow-y: auto; background: rgba(11,15,23,0.7); border: 1px solid var(--border-color); border-radius: 8px; padding: 12px; margin-bottom: 20px; font-family: monospace; font-size: 0.9rem; color: #a5f3fc;">
                ${domains.map(d => `<div>• ${d}</div>`).join('')}
            </div>
            
            <div style="background: rgba(16,185,129,0.08); border: 1px solid rgba(16,185,129,0.3); border-radius: 12px; padding: 16px; margin-bottom: 24px;">
                <div style="color: #10b981; font-weight: bold; margin-bottom: 4px;">✓ Bezpłatny transfer NASK (0 zł)</div>
                <div style="font-size: 0.85rem; color: var(--text-muted);">Po utworzeniu darmowego konta wprowadzisz kody AuthInfo, a przeniesienie nastąpi automatycznie bez przerw w działaniu usług.</div>
            </div>

            <a href="/account/create" class="btn-v2 btn-primary-v2 btn-block btn-lg" style="display: block; text-align: center; text-decoration: none;">
                Załóż Darmowe Konto i Przenieś Domeny
            </a>
        `;
        cartModal.classList.remove('hidden');
    };

    // Open Single Domain Cart Modal Window
    window.openCartModal = function(domain, regPrice, renewPrice) {
        if (!cartModalBody || !cartModal) return;

        if (modalTitle) modalTitle.textContent = 'Zamówienie Domeny';

        const grossPrice = regPrice * 1.23;

        cartModalBody.innerHTML = `
            <div style="margin-bottom: 20px;">
                <div style="font-size: 0.85rem; color: var(--text-muted);">Rejestracja domeny:</div>
                <div style="font-size: 1.5rem; font-weight: 700; font-family: var(--font-heading); color: var(--primary-cyan);">${domain}</div>
            </div>
            
            <div style="background: rgba(255,255,255,0.03); border: 1px solid var(--border-color); border-radius: 12px; padding: 16px; margin-bottom: 20px;">
                <div style="display: flex; justify-content: space-between; margin-bottom: 8px;">
                    <span>Rejestracja domeny (1 rok)</span>
                    <strong>${formatPLN(regPrice)}</strong>
                </div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 8px; font-size: 0.9rem; color: var(--text-muted);">
                    <span>Odnowienie w kolejnych latach</span>
                    <span>${formatPLN(renewPrice)}/rok</span>
                </div>
                <div style="display: flex; justify-content: space-between; margin-bottom: 8px; font-size: 0.9rem; color: var(--text-muted);">
                    <span>Ochrona prywatności WHOIS</span>
                    <span style="color: #10b981; font-weight: 600;">GRATIS</span>
                </div>
                <hr style="border: none; border-top: 1px solid var(--border-color); margin: 12px 0;">
                <div style="display: flex; justify-content: space-between; font-size: 1.1rem; font-weight: 700;">
                    <span>Do zapłaty:</span>
                    <span style="color: var(--primary-cyan);">${formatPLN(regPrice)} <small style="font-size: 0.8rem; font-weight: normal; color: var(--text-muted);">(${formatPLN(grossPrice)} brutto)</small></span>
                </div>
            </div>

            <form action="/basket/register-domain" method="POST">
                <input type="hidden" name="domain_name" value="${domain}">
                <button type="submit" class="btn-v2 btn-primary-v2 btn-block btn-lg">
                    💳 Przejdź do Płatności (${formatPLN(regPrice)})
                </button>
            </form>
        `;
        cartModal.classList.remove('hidden');
    };

    // Modal Close Triggers
    if (btnCloseCart) {
        btnCloseCart.addEventListener('click', () => {
            if (cartModal) cartModal.classList.add('hidden');
        });
    }

    if (cartModal) {
        cartModal.addEventListener('click', (e) => {
            if (e.target === cartModal) {
                cartModal.classList.add('hidden');
            }
        });
    }

    // Modal ESC Key Listener
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' || e.key === 'Esc') {
            if (cartModal && !cartModal.classList.contains('hidden')) {
                cartModal.classList.add('hidden');
            }
        }
    });

    // Initial bulk calculator run
    calculateBulkSavings();
});
