let currentUser = "";
let currentRole = "STUDENT"; // STUDENT, CAFE_ADMIN, or HIGH_ADMIN
let assignedCafe = "NONE";
let currentAdminPass = "";
let waitingForPassword = false;
let lastSearchState = null;

// Exact mapping of all 19 UM cafes to images + Google Maps / Waze / Apple Maps destinations
const CAFE_IMAGE_MAP = [
    {
        name: "Kafe KK10 (Tun Ahmad Zaidi)",
        aliases: ["kk10", "tun ahmad zaidi"],
        img: "images/kk10.jpeg",
        mapQuery: "Kolej Kediaman Tun Ahmad Zaidi Universiti Malaya"
    },
    {
        name: "Kafe KK11 (Ungku Aziz)",
        aliases: ["kk11", "ungku aziz"],
        img: "images/kk11.jpeg",
        mapQuery: "Kolej Kediaman Ungku Aziz Universiti Malaya"
    },
    {
        name: "Kafe KK12 (Raja Dr. Nazrin Shah)",
        aliases: ["kk12", "nazrin shah"],
        img: "images/kk12.jpeg",
        mapQuery: "Kolej Kediaman Raja Dr. Nazrin Shah Universiti Malaya"
    },
    {
        name: "Kafe KK13 (Kolej Kediaman Ketiga Belas)",
        aliases: ["kk13", "ketiga belas"],
        img: "images/kk13.jpeg",
        mapQuery: "Kolej Kediaman Ketiga Belas Universiti Malaya"
    },
    {
        name: "Kafe KK1 (Tuanku Abdul Rahman)",
        aliases: ["kk1", "tuanku abdul rahman"],
        img: "images/kk1.jpeg",
        mapQuery: "Kolej Kediaman Tuanku Abdul Rahman Universiti Malaya"
    },
    {
        name: "Kafe KK2 (Tuanku Bahiyah)",
        aliases: ["kk2", "tuanku bahiyah"],
        img: "images/kk2.jpeg",
        mapQuery: "Kolej Kediaman Tuanku Bahiyah Universiti Malaya"
    },
    {
        name: "Kafe KK3 (Tuanku Kurshiah)",
        aliases: ["kk3", "tuanku kurshiah"],
        img: "images/kk3.jpeg",
        mapQuery: "Kolej Kediaman Tuanku Kurshiah Universiti Malaya"
    },
    {
        name: "Kafe KK4 (Bestari)",
        aliases: ["kk4", "bestari"],
        img: "images/kk4.jpeg",
        mapQuery: "Kolej Kediaman Bestari Universiti Malaya"
    },
    {
        name: "Kafe KK5 (Dayasari)",
        aliases: ["kk5", "dayasari"],
        img: "images/kk5.jpeg",
        mapQuery: "Kolej Kediaman Dayasari Universiti Malaya"
    },
    {
        name: "Kafe KK6 (Ibnu Sina)",
        aliases: ["kk6", "ibnu sina"],
        img: "images/kk6.jpeg",
        mapQuery: "Kolej Kediaman Ibnu Sina Universiti Malaya"
    },
    {
        name: "Kafe KK7 (Za'ba)",
        aliases: ["kk7", "za'ba", "zaba"],
        img: "images/kk7.jpeg",
        mapQuery: "Kolej Kediaman Za'ba Universiti Malaya"
    },
    {
        name: "Kafe KK8 (Kinabalu)",
        aliases: ["kk8", "kinabalu"],
        img: "images/kk8.jpeg",
        mapQuery: "Kolej Kediaman Kinabalu Universiti Malaya"
    },
    {
        name: "Kafe KK9 (Tun Syed Zahiruddin)",
        aliases: ["kk9", "syed zahiruddin"],
        img: "images/kk9.jpeg",
        mapQuery: "Kolej Kediaman Tun Syed Zahiruddin Universiti Malaya"
    },
    {
        name: "Kafe FSKTM",
        aliases: ["fsktm", "computer science"],
        img: "images/fsktm.jpeg",
        mapQuery: "Fakulti Sains Komputer dan Teknologi Maklumat Universiti Malaya"
    },
    {
        name: "Kafe Fakulti Sains",
        aliases: ["fakulti sains", "faculty of science"],
        img: "images/sains.jpeg",
        mapQuery: "Fakulti Sains Universiti Malaya"
    },
    {
        name: "Kafe Fakulti Kejuruteraan",
        aliases: ["kejuruteraan", "engineering"],
        img: "images/engineer.jpeg",
        mapQuery: "Fakulti Kejuruteraan Universiti Malaya"
    },
    {
        name: "Kafe Fakulti Perniagaan & Ekonomi",
        aliases: ["perniagaan", "ekonomi", "fbec", "business"],
        img: "images/fbec.jpeg",
        mapQuery: "Fakulti Perniagaan dan Ekonomi Universiti Malaya"
    },
    {
        name: "He & She Coffee",
        aliases: ["he & she", "he and she", "perpustakaan utama", "xi guang xi"],
        img: "images/he and she cofee.jpeg",
        mapQuery: "Perpustakaan 24 Jam Xi Guang Xi Universiti Malaya"
    },
    {
        name: "Medan Selera KPS",
        aliases: ["kps", "perdanasiswa"],
        img: "images/kps.jpeg",
        mapQuery: "Kompleks Perdanasiswa Universiti Malaya"
    }
];

function findRecommendedCafe(aiText, matchedText) {
    const lowerAi = (aiText || "").toLowerCase();

    for (const entry of CAFE_IMAGE_MAP) {
        if (lowerAi.includes(entry.name.toLowerCase())) {
            return entry;
        }
    }

    for (const entry of CAFE_IMAGE_MAP) {
        for (const alias of entry.aliases) {
            const pattern = new RegExp("\\b" + alias.replace(/[.*+?^${}()|[\]\\]/g, "\\$&") + "\\b", "i");
            if (pattern.test(lowerAi)) {
                return entry;
            }
        }
    }

    const lowerMatched = (matchedText || "").toLowerCase();
    for (const entry of CAFE_IMAGE_MAP) {
        if (lowerMatched.includes(entry.name.toLowerCase())) {
            return entry;
        }
    }

    return null;
}

function parseReviewLines(rawText) {
    if (!rawText || !rawText.trim()) return [];
    const list = [];
    rawText.split("\n").forEach(line => {
        const clean = line.trim();
        if (!clean) return;
        const parts = clean.split("|");
        if (parts.length >= 4) {
            const rating = Math.min(5, Math.max(1, parseInt(parts[2].trim(), 10) || 5));
            list.push({
                cafe: parts[0].trim(),
                matric: parts[1].trim(),
                rating,
                comment: parts.slice(3).join("|").trim()
            });
        }
    });
    return list.reverse();
}

function renderReviewCards(container, reviews, emptyMessage) {
    container.innerHTML = "";
    if (reviews.length === 0) {
        const emptyEl = document.createElement("div");
        emptyEl.className = "review-empty-msg";
        emptyEl.textContent = emptyMessage;
        container.appendChild(emptyEl);
        return;
    }

    reviews.forEach(rev => {
        const stars = "★".repeat(rev.rating) + "☆".repeat(5 - rev.rating);
        const card = document.createElement("div");
        card.className = "review-card";

        const topRow = document.createElement("div");
        topRow.className = "review-card-top";

        const cafeSpan = document.createElement("span");
        cafeSpan.className = "review-cafe-name";
        cafeSpan.textContent = rev.cafe;

        const starsSpan = document.createElement("span");
        starsSpan.className = "review-stars-badge";
        starsSpan.textContent = `${stars} (${rev.rating}/5)`;

        topRow.appendChild(cafeSpan);
        topRow.appendChild(starsSpan);

        const commentP = document.createElement("p");
        commentP.className = "review-comment-text";
        commentP.textContent = `"${rev.comment}"`;

        const authorDiv = document.createElement("div");
        authorDiv.className = "review-author-tag";
        authorDiv.textContent = `Posted by UM Student ${rev.matric}`;

        card.appendChild(topRow);
        card.appendChild(commentP);
        card.appendChild(authorDiv);
        container.appendChild(card);
    });
}

async function loadSelectedCafeReviews(cafeName) {
    const box = document.getElementById("selectedCafeReviewsBox");
    const titleEl = document.getElementById("selectedCafeReviewsTitle");
    const listEl = document.getElementById("selectedCafeReviewsList");

    titleEl.textContent = "Student Reviews for " + cafeName;
    listEl.innerHTML = '<div class="review-empty-msg">Loading reviews...</div>';
    box.classList.remove("hidden");

    try {
        const res = await fetch("/api/reviews?t=" + Date.now());
        const rawText = await res.text();
        const allReviews = parseReviewLines(rawText);
        const matching = allReviews.filter(r => r.cafe.toLowerCase() === cafeName.toLowerCase());

        renderReviewCards(
            listEl,
            matching,
            "No student reviews yet for " + cafeName + ". Switch to the Cafe Reviews tab to leave the first review!"
        );
    } catch (err) {
        listEl.innerHTML = '<div class="review-empty-msg">Unable to load reviews for ' + cafeName + '.</div>';
    }
}

function formatMenuDisplay(rawMenu) {
    if (!rawMenu || !rawMenu.trim()) return "No menu items listed";
    return rawMenu.split(",").map(entry => {
        const clean = entry.trim();
        const colonIdx = clean.lastIndexOf(":");
        if (colonIdx !== -1 && colonIdx < clean.length - 1) {
            const dish = clean.substring(0, colonIdx).trim();
            const price = parseFloat(clean.substring(colonIdx + 1).trim());
            if (!isNaN(price)) {
                return `${dish} (RM${price.toFixed(2)})`;
            }
        }
        return clean;
    }).join(", ");
}

const loginSection = document.getElementById("loginSection");
const appSection = document.getElementById("appSection");
const loginError = document.getElementById("loginError");
const matricInput = document.getElementById("matricInput");
const passwordGroup = document.getElementById("passwordGroup");
const passwordInput = document.getElementById("passwordInput");
const adminRolePrompt = document.getElementById("adminRolePrompt");
const loginSubmitBtn = document.getElementById("loginSubmitBtn");
const displayMatric = document.getElementById("displayMatric");

const tabFinderBtn = document.getElementById("tabFinderBtn");
const tabReviewsBtn = document.getElementById("tabReviewsBtn");
const tabAdminBtn = document.getElementById("tabAdminBtn");
const finderTab = document.getElementById("finderTab");
const reviewsTab = document.getElementById("reviewsTab");
const adminTab = document.getElementById("adminTab");

const weeklyBudgetInput = document.getElementById("weeklyBudgetInput");
const mealsPerDayInput = document.getElementById("mealsPerDayInput");
const perMealDisplay = document.getElementById("perMealDisplay");

passwordGroup.style.display = "none";

function updatePerMealBudget() {
    const weekly = parseFloat(weeklyBudgetInput.value) || 0;
    const meals = parseInt(mealsPerDayInput.value, 10) || 1;
    const perMeal = weekly / (meals * 7);
    perMealDisplay.textContent = "RM " + perMeal.toFixed(2);
}

weeklyBudgetInput.addEventListener("input", updatePerMealBudget);
mealsPerDayInput.addEventListener("change", updatePerMealBudget);

matricInput.addEventListener("input", () => {
    if (waitingForPassword) {
        waitingForPassword = false;
        passwordGroup.style.display = "none";
        passwordInput.value = "";
        loginSubmitBtn.textContent = "Verify & Continue";
        loginError.classList.add("hidden");
    }
});

function activateSession(user, role, cafeName, adminPass) {
    currentUser = user;
    currentRole = role;
    assignedCafe = cafeName || "NONE";
    currentAdminPass = adminPass || "";

    sessionStorage.setItem("kafeUser", currentUser);
    sessionStorage.setItem("kafeRole", currentRole);
    sessionStorage.setItem("kafeAssignedCafe", assignedCafe);
    sessionStorage.setItem("kafeAdminPass", currentAdminPass);

    const cafeAiCoachCard = document.getElementById("cafeAiCoachCard");
    const statusCard = document.getElementById("statusCard");
    const menuManageCard = document.getElementById("menuManageCard");
    const highAdminAiCard = document.getElementById("highAdminAiCard");
    const addCafeCard = document.getElementById("addCafeCard");
    const deleteCafeCard = document.getElementById("deleteCafeCard");
    const adminScopeBanner = document.getElementById("adminScopeBanner");

    if (role === "HIGH_ADMIN") {
        displayMatric.textContent = user + " (High Admin)";
        tabAdminBtn.classList.remove("hidden");
        cafeAiCoachCard.classList.add("hidden");
        statusCard.classList.add("hidden");
        menuManageCard.classList.add("hidden");
        highAdminAiCard.classList.remove("hidden");
        addCafeCard.classList.remove("hidden");
        deleteCafeCard.classList.remove("hidden");
        adminScopeBanner.innerHTML = "Access Level: <strong>High Admin</strong> — Campus-wide AI insights & eatery management";
    } else if (role === "CAFE_ADMIN") {
        displayMatric.textContent = user + " (" + assignedCafe + " Admin)";
        tabAdminBtn.classList.remove("hidden");
        cafeAiCoachCard.classList.remove("hidden");
        statusCard.classList.remove("hidden");
        menuManageCard.classList.remove("hidden");
        highAdminAiCard.classList.add("hidden");
        addCafeCard.classList.add("hidden");
        deleteCafeCard.classList.add("hidden");
        adminScopeBanner.innerHTML = "Assigned Stall Only: <strong>" + assignedCafe + "</strong>";
    } else {
        displayMatric.textContent = user + " (Student)";
        tabAdminBtn.classList.add("hidden");
        cafeAiCoachCard.classList.add("hidden");
        statusCard.classList.add("hidden");
        menuManageCard.classList.add("hidden");
        highAdminAiCard.classList.add("hidden");
        addCafeCard.classList.add("hidden");
        deleteCafeCard.classList.add("hidden");
    }

    loginSection.classList.add("hidden");
    appSection.classList.remove("hidden");
    refreshAllData();
}

if (sessionStorage.getItem("kafeUser")) {
    activateSession(
        sessionStorage.getItem("kafeUser"),
        sessionStorage.getItem("kafeRole") || "STUDENT",
        sessionStorage.getItem("kafeAssignedCafe") || "NONE",
        sessionStorage.getItem("kafeAdminPass") || ""
    );
}

// Two-Step Login
document.getElementById("loginForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const userVal = matricInput.value.trim();
    const passVal = waitingForPassword ? passwordInput.value.trim() : "";

    try {
        let url = `/api/login?matric=${encodeURIComponent(userVal)}`;
        if (waitingForPassword) {
            url += `&password=${encodeURIComponent(passVal)}`;
        }

        const res = await fetch(url);
        const text = await res.text();
        const parts = text.split("|");

        if (parts[0] === "NEED_PASSWORD") {
            waitingForPassword = true;
            adminRolePrompt.innerHTML = `Detected: <strong>${parts[1]}</strong>`;
            passwordGroup.style.display = "flex";
            loginSubmitBtn.textContent = "Login as Admin";
            loginError.classList.add("hidden");
            passwordInput.focus();
        } else if (parts[0] === "OK") {
            loginError.classList.add("hidden");
            const role = parts[1];
            const cafe = parts[2] || "NONE";
            activateSession(userVal, role, cafe, passVal);
        } else {
            loginError.textContent = parts[1] || text;
            loginError.classList.remove("hidden");
        }
    } catch (err) {
        loginError.textContent = "Failed to connect to Java backend.";
        loginError.classList.remove("hidden");
    }
});

// Switch ID / Logout
document.getElementById("logoutBtn").addEventListener("click", () => {
    currentUser = "";
    currentRole = "STUDENT";
    assignedCafe = "NONE";
    currentAdminPass = "";
    waitingForPassword = false;

    sessionStorage.removeItem("kafeUser");
    sessionStorage.removeItem("kafeRole");
    sessionStorage.removeItem("kafeAssignedCafe");
    sessionStorage.removeItem("kafeAdminPass");

    matricInput.value = "";
    passwordInput.value = "";
    passwordGroup.style.display = "none";
    loginSubmitBtn.textContent = "Verify & Continue";
    loginError.classList.add("hidden");

    document.getElementById("cafeAiOutputBox").classList.add("hidden");
    document.getElementById("highAdminAiOutputBox").classList.add("hidden");

    switchTab("finder");
    appSection.classList.add("hidden");
    loginSection.classList.remove("hidden");
});

// Tab Switching
function switchTab(target) {
    [tabFinderBtn, tabReviewsBtn, tabAdminBtn].forEach(btn => btn.classList.remove("active"));
    [finderTab, reviewsTab, adminTab].forEach(panel => panel.classList.add("hidden"));

    if (target === "finder") {
        tabFinderBtn.classList.add("active");
        finderTab.classList.remove("hidden");
    } else if (target === "reviews") {
        tabReviewsBtn.classList.add("active");
        reviewsTab.classList.remove("hidden");
        loadCafesAndReviews();
    } else if (target === "admin") {
        tabAdminBtn.classList.add("active");
        adminTab.classList.remove("hidden");
        refreshAllData();
    }
}

tabFinderBtn.addEventListener("click", () => switchTab("finder"));
tabReviewsBtn.addEventListener("click", () => switchTab("reviews"));
tabAdminBtn.addEventListener("click", () => switchTab("admin"));

// Live Cafe Status Board + Assigned Cafe Menu & Auto-Calculated Price Range
async function loadLiveStatusBoard() {
    const container = document.getElementById("liveStatusList");
    try {
        const res = await fetch("/api/status?t=" + Date.now());
        const text = await res.text();
        if (!text.trim()) {
            container.textContent = "No campus cafes registered.";
            return;
        }

        container.innerHTML = "";
        const statusLines = text.split("\n").filter(l => l.trim());
        statusLines.sort((a, b) => {
            const aName = a.split("|")[0] || "";
            const bName = b.split("|")[0] || "";
            const aKK = aName.match(/KK\s*(\d+)/i);
            const bKK = bName.match(/KK\s*(\d+)/i);
            if (aKK && bKK) return parseInt(aKK[1], 10) - parseInt(bKK[1], 10);
            if (aKK) return -1;
            if (bKK) return 1;
            return aName.localeCompare(bName);
        });
        statusLines.forEach(line => {
            const [name, location, minPrice, maxPrice, type, status, note, menuItems] = line.split("|");
            const isOpen = status === "OPEN";
            const rangeText = (minPrice === maxPrice) ? `RM${minPrice}` : `RM${minPrice} – RM${maxPrice}`;

            const item = document.createElement("div");
            item.className = "status-item";
            item.innerHTML = `
                <div>
                    <strong>${name}</strong> <span style="color:#1e3a8a;font-size:0.75rem;">[${type}]</span>
                    <div class="status-meta">${location} • Budget: ${rangeText} • ${note}</div>
                </div>
                <span class="badge ${isOpen ? "badge-open" : "badge-closed"}">${status}</span>
            `;
            container.appendChild(item);

            if (currentRole === "CAFE_ADMIN" && name.toLowerCase() === assignedCafe.toLowerCase()) {
                const currentPriceRangeDisplay = document.getElementById("currentPriceRangeDisplay");
                const currentMenuDisplay = document.getElementById("currentMenuDisplay");
                const deleteMenuSelect = document.getElementById("deleteMenuSelect");

                if (currentPriceRangeDisplay) {
                    currentPriceRangeDisplay.textContent = rangeText;
                }
                if (currentMenuDisplay) {
                    currentMenuDisplay.textContent = formatMenuDisplay(menuItems);
                }
                if (deleteMenuSelect) {
                    deleteMenuSelect.innerHTML = "";
                    (menuItems || "").split(",").forEach(m => {
                        const clean = m.trim();
                        if (clean) {
                            const opt = document.createElement("option");
                            opt.value = clean;
                            opt.textContent = formatMenuDisplay(clean);
                            deleteMenuSelect.appendChild(opt);
                        }
                    });
                }
            }
        });
    } catch (e) {
        container.textContent = "Unable to load live cafe status.";
    }
}

document.getElementById("refreshStatusBtn").addEventListener("click", loadLiveStatusBoard);

// Render the AI advisor reply as clean sections: headings, bullet cards and
// highlighted keywords, instead of one dense <pre> text block.
function renderAiAdvice(container, rawText) {
    container.innerHTML = "";
    if (!rawText || !rawText.trim()) return;

    // A line is a heading if it has no bullet marker and is short.
    const isHeading = line => {
        const t = line.trim();
        return t.length > 0 && t.length <= 60 && !t.startsWith("•") && !t.startsWith("-") && !t.startsWith("*");
    };

    const lines = rawText.split("\n");
    let currentSection = null; // {title, items: []}

    const flushSection = () => {
        if (!currentSection) return;
        const section = document.createElement("div");
        section.className = "ai-advice-section";

        if (currentSection.title) {
            const titleEl = document.createElement("div");
            titleEl.className = "ai-advice-section-title";
            titleEl.textContent = currentSection.title;
            section.appendChild(titleEl);
        }

        currentSection.items.forEach(item => {
            const itemEl = document.createElement("div");
            itemEl.className = "ai-advice-item";
            itemEl.appendChild(formatAiItemText(item));
            section.appendChild(itemEl);
        });

        container.appendChild(section);
        currentSection = null;
    };

    lines.forEach(rawLine => {
        const line = rawLine.trim();
        if (!line) { flushSection(); return; }

        if (isHeading(line)) {
            flushSection();
            currentSection = { title: line.replace(/:$/, ""), items: [] };
        } else {
            const text = line.replace(/^[•\-*]\s*/, "");
            if (!currentSection) currentSection = { title: null, items: [] };
            currentSection.items.push(text);
        }
    });
    flushSection();
}

// Turns "Label: rest of sentence" into a bold label + normal text,
// and highlights RM amounts so budget figures stand out.
function formatAiItemText(itemText) {
    const fragment = document.createDocumentFragment();
    const colonIdx = itemText.indexOf(": ");
    const startsWithLabel = colonIdx > 0 && colonIdx <= 40;

    if (startsWithLabel) {
        const labelSpan = document.createElement("span");
        labelSpan.className = "ai-advice-label";
        labelSpan.textContent = itemText.substring(0, colonIdx + 1) + " ";
        fragment.appendChild(labelSpan);
        appendWithPriceHighlight(itemText.substring(colonIdx + 2), fragment);
    } else {
        appendWithPriceHighlight(itemText, fragment);
    }
    return fragment;
}

function appendWithPriceHighlight(text, fragment) {
    // Wrap every RM amount in a highlighted badge
    const parts = text.split(/(RM\s?\d+(?:\.\d{1,2})?)/g);
    parts.forEach(part => {
        if (/^RM\s?\d+(?:\.\d{1,2})?$/.test(part)) {
            const badge = document.createElement("span");
            badge.className = "ai-advice-price";
            badge.textContent = part;
            fragment.appendChild(badge);
        } else if (part) {
            fragment.appendChild(document.createTextNode(part));
        }
    });
}

// Render the backend's matching-cafe list as clean, readable cards
// instead of one long pipe-separated text block.
function renderMatchedCafeCards(container, rawText, isError) {
    container.innerHTML = "";
    if (isError || !rawText || !rawText.includes("- ")) {
        const msg = document.createElement("div");
        msg.className = "review-empty-msg";
        msg.textContent = rawText || "No cafes matched your search.";
        container.appendChild(msg);
        return;
    }

    const lines = rawText.split("\n").filter(l => l.trim().startsWith("- "));
    if (lines.length === 0) {
        const msg = document.createElement("div");
        msg.className = "review-empty-msg";
        msg.textContent = rawText;
        container.appendChild(msg);
        return;
    }

    lines.forEach(line => {
        const t = line.trim().substring(2); // strip "- "
        const card = document.createElement("div");
        card.className = "matched-cafe-card";

        // Format: Name (Location) [TYPE] | Range RMx - RMy | Menu: ... | Tip: ...
        // Names can contain parentheses (e.g. "Kafe KK10 (Tun Ahmad Zaidi)"),
        // so anchor on the [TYPE] tag and take the last parenthesized group before it.
        const typeIdx = t.indexOf("[RESIDENTIAL]") !== -1 ? t.indexOf("[RESIDENTIAL]") : t.indexOf("[FACULTY]");
        let nameMatch = null;
        if (typeIdx !== -1) {
            const before = t.substring(0, typeIdx).trim();
            const openIdx = before.lastIndexOf("(");
            if (openIdx !== -1 && before.endsWith(")")) {
                nameMatch = [before.substring(0, openIdx).trim(),
                             before.substring(openIdx + 1, before.length - 1).trim(),
                             t.substring(typeIdx + 1, t.indexOf("]", typeIdx))];
            }
        }
        const rangeMatch = t.match(/Range (RM[\d.]+) - (RM[\d.]+)/);
        const menuMatch = t.match(/Menu: (.*?)(?=\s*\| Tip:|$)/);
        const tipMatch = t.match(/Tip: (.*)$/);

        const header = document.createElement("div");
        header.className = "matched-cafe-header";

        const nameSpan = document.createElement("span");
        nameSpan.className = "matched-cafe-name";
        nameSpan.textContent = nameMatch ? nameMatch[1] : t.split("|")[0].trim();

        if (rangeMatch) {
            const rangeSpan = document.createElement("span");
            rangeSpan.className = "matched-cafe-range";
            rangeSpan.textContent = `${rangeMatch[1]} - ${rangeMatch[2]}`;
            header.appendChild(nameSpan);
            header.appendChild(rangeSpan);
        } else {
            header.appendChild(nameSpan);
        }
        card.appendChild(header);

        if (nameMatch) {
            const locDiv = document.createElement("div");
            locDiv.className = "matched-cafe-location";
            locDiv.textContent = nameMatch[2];
            card.appendChild(locDiv);
        }

        const metaRow = document.createElement("div");
        metaRow.className = "matched-cafe-meta";
        if (nameMatch) {
            const typeTag = document.createElement("span");
            typeTag.className = "matched-cafe-type " + (nameMatch[3] === "RESIDENTIAL" ? "type-residential" : "type-faculty");
            typeTag.textContent = nameMatch[3];
            metaRow.appendChild(typeTag);
        }
        if (rangeMatch) {
            const rangeText = document.createElement("span");
            rangeText.textContent = "Price range: " + rangeMatch[1] + " - " + rangeMatch[2];
            metaRow.appendChild(rangeText);
        }
        card.appendChild(metaRow);

        if (menuMatch && menuMatch[1].trim()) {
            const menuWrap = document.createElement("div");
            menuWrap.className = "matched-cafe-menu";
            const menuTitle = document.createElement("div");
            menuTitle.className = "matched-cafe-menu-title";
            menuTitle.textContent = "Menu";
            menuWrap.appendChild(menuTitle);
            menuMatch[1].split(",").forEach(item => {
                const clean = item.trim();
                const colonIdx = clean.lastIndexOf(":");
                const row = document.createElement("div");
                row.className = "matched-menu-item";
                if (colonIdx !== -1) {
                    const dish = document.createElement("span");
                    dish.className = "matched-menu-dish";
                    dish.textContent = clean.substring(0, colonIdx).trim();
                    const price = parseFloat(clean.substring(colonIdx + 1).trim());
                    const priceSpan = document.createElement("span");
                    priceSpan.className = "matched-menu-price";
                    priceSpan.textContent = isNaN(price) ? "" : "RM" + price.toFixed(2);
                    row.appendChild(dish);
                    row.appendChild(priceSpan);
                } else {
                    row.textContent = clean;
                }
                menuWrap.appendChild(row);
            });
            card.appendChild(menuWrap);
        }

        if (tipMatch && tipMatch[1].trim()) {
            const tipDiv = document.createElement("div");
            tipDiv.className = "matched-cafe-tip";
            tipDiv.textContent = "💡 " + tipMatch[1].trim();
            card.appendChild(tipDiv);
        }

        container.appendChild(card);
    });
}

// Student Budget & AI Finder + Photo + Map + Filtered Student Reviews
document.getElementById("finderForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const weeklyBudget = weeklyBudgetInput.value;
    const mealsPerDay = mealsPerDayInput.value;
    const preference = document.getElementById("prefInput").value.trim();
    const drinkPreference = document.getElementById("drinkInput").value.trim();

    if (!preference && !drinkPreference) {
        alert("Please fill in at least one: Food Preference or Drinks Preference.");
        return;
    }

    const findBtn = document.getElementById("findBtn");
    const resultBox = document.getElementById("aiResultBox");
    const matchedOutput = document.getElementById("matchedOutput");
    const aiOutput = document.getElementById("aiOutput");
    const recommendedCafeCard = document.getElementById("recommendedCafeCard");
    const recommendedCafeImg = document.getElementById("recommendedCafeImg");
    const recommendedCafeCaption = document.getElementById("recommendedCafeCaption");
    const recommendedCafeMap = document.getElementById("recommendedCafeMap");
    const gmapsNavBtn = document.getElementById("gmapsNavBtn");
    const wazeNavBtn = document.getElementById("wazeNavBtn");
    const appleMapsNavBtn = document.getElementById("appleMapsNavBtn");
    const selectedCafeReviewsBox = document.getElementById("selectedCafeReviewsBox");
    const saveReportBtn = document.getElementById("saveReportBtn");
    const reportStatusMsg = document.getElementById("reportStatusMsg");

    findBtn.disabled = true;
    findBtn.textContent = "Analyzing Cafes, Reviews & Asking Gemini AI...";
    resultBox.classList.remove("hidden");
    recommendedCafeCard.classList.add("hidden");
    selectedCafeReviewsBox.classList.add("hidden");
    reportStatusMsg.classList.add("hidden");
    matchedOutput.textContent = "Searching open campus eateries...";
    aiOutput.textContent = "Waiting for Gemini AI response...";

    try {
        const url = `/api/recommend?matric=${encodeURIComponent(currentUser)}&weeklyBudget=${encodeURIComponent(weeklyBudget)}&mealsPerDay=${encodeURIComponent(mealsPerDay)}&preference=${encodeURIComponent(preference)}&drink=${encodeURIComponent(drinkPreference)}&t=${Date.now()}`;
        const res = await fetch(url);
        const text = await res.text();
        const parts = text.split("###SPLIT###");

        if (parts[0] === "OK") {
            renderMatchedCafeCards(matchedOutput, parts[1]);
            renderAiAdvice(aiOutput, parts[2]);

            const pickedCafe = findRecommendedCafe(parts[2], parts[1]);
            if (pickedCafe) {
                const encodedDest = encodeURIComponent(pickedCafe.mapQuery);
                recommendedCafeImg.src = pickedCafe.img;
                recommendedCafeImg.alt = pickedCafe.name;
                recommendedCafeCaption.textContent = "AI Recommended Spot: " + pickedCafe.name;
                recommendedCafeMap.src = `https://maps.google.com/maps?q=${encodedDest}&z=16&output=embed`;
                gmapsNavBtn.href = `https://www.google.com/maps/dir/?api=1&destination=${encodedDest}`;
                wazeNavBtn.href = `https://waze.com/ul?q=${encodedDest}&navigate=yes`;
                appleMapsNavBtn.href = `https://maps.apple.com/?daddr=${encodedDest}&dirflg=w`;
                recommendedCafeCard.classList.remove("hidden");

                await loadSelectedCafeReviews(pickedCafe.name);
            }

            saveReportBtn.classList.remove("hidden");
            lastSearchState = {
                matric: currentUser,
                weeklyBudget,
                mealsPerDay,
                preference,
                drinkPreference,
                matched: parts[1],
                advice: parts[2]
            };
        } else {
            matchedOutput.textContent = parts[1] || text;
            renderMatchedCafeCards(matchedOutput, parts[1] || text, true);
            aiOutput.textContent = "Adjust your weekly budget, meals per day, or food preference and try again.";
            renderAiAdvice(aiOutput, "");
            recommendedCafeCard.classList.add("hidden");
            selectedCafeReviewsBox.classList.add("hidden");
            saveReportBtn.classList.add("hidden");
            lastSearchState = null;
        }
    } catch (err) {
        matchedOutput.textContent = "Failed to connect to Java backend.";        aiOutput.textContent = err.message;        recommendedCafeCard.classList.add("hidden");
        selectedCafeReviewsBox.classList.add("hidden");
        saveReportBtn.classList.add("hidden");
    } finally {
        findBtn.disabled = false;
        findBtn.textContent = "Find Open Cafes & Ask AI";
    }
});

// Save Weekly Budget Report
document.getElementById("saveReportBtn").addEventListener("click", async () => {
    if (!lastSearchState) return;
    const msg = document.getElementById("reportStatusMsg");

    try {
        const body = new URLSearchParams(lastSearchState).toString();
        const res = await fetch("/api/saveReport", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        if (reply === "OK") {
            msg.textContent = "Saved successfully to data/budget_report.txt!";
            msg.className = "success";
        } else {
            msg.textContent = reply;
            msg.className = "error";
        }
        msg.classList.remove("hidden");
    } catch (err) {
        msg.textContent = "Error saving report: " + err.message;
        msg.className = "error";
        msg.classList.remove("hidden");
    }
});

// Load Cafe Dropdowns & Render Styled Review Cards
// Sort cafe names: Kafe KK1-KK13 by number first, then the rest alphabetically.
function sortCafeNames(names) {
    const kk = [];
    const others = [];
    names.forEach(name => {
        const m = name.match(/KK\s*(\d+)/i);
        if (m) kk.push({ name, num: parseInt(m[1], 10) });
        else others.push(name);
    });
    kk.sort((a, b) => a.num - b.num);
    others.sort((a, b) => a.localeCompare(b));
    return [...kk.map(k => k.name), ...others];
}

async function loadCafesAndReviews() {
    const reviewsList = document.getElementById("reviewsList");
    const reviewCountBadge = document.getElementById("reviewCountBadge");

    try {
        const cafesRes = await fetch("/api/cafes?t=" + Date.now());
        const cafesText = await cafesRes.text();
        const names = sortCafeNames(cafesText ? cafesText.split("|") : []);

        ["cafeSelect", "deleteCafeSelect"].forEach(selectId => {
            const el = document.getElementById(selectId);
            if (!el) return;
            const prevVal = el.value;
            el.innerHTML = "";
            names.forEach(name => {
                const opt = document.createElement("option");
                opt.value = name;
                opt.textContent = name;
                el.appendChild(opt);
            });
            if (prevVal && names.includes(prevVal)) {
                el.value = prevVal;
            }
        });

        const adminCafeSelect = document.getElementById("adminCafeSelect");
        if (adminCafeSelect) {
            adminCafeSelect.innerHTML = "";
            const allowedNames = (currentRole === "CAFE_ADMIN")
                ? names.filter(n => n.toLowerCase() === assignedCafe.toLowerCase())
                : names;

            allowedNames.forEach(name => {
                const opt = document.createElement("option");
                opt.value = name;
                opt.textContent = name;
                adminCafeSelect.appendChild(opt);
            });
        }

        const reviewsRes = await fetch("/api/reviews?t=" + Date.now());
        const rawReviews = await reviewsRes.text();
        const parsedReviews = parseReviewLines(rawReviews);

        if (reviewCountBadge) {
            reviewCountBadge.textContent = parsedReviews.length + (parsedReviews.length === 1 ? " review" : " reviews");
        }

        // Populate the "select cafe first" review filter dropdown
        const reviewFilterSelect = document.getElementById("reviewFilterSelect");
        if (reviewFilterSelect) {
            const prevFilter = reviewFilterSelect.value;
            reviewFilterSelect.innerHTML = '<option value="">-- Select a cafe first --</option>';
            names.forEach(name => {
                const opt = document.createElement("option");
                opt.value = name;
                opt.textContent = name;
                reviewFilterSelect.appendChild(opt);
            });
            if (prevFilter && names.includes(prevFilter)) {
                reviewFilterSelect.value = prevFilter;
            }
            applyReviewFilter(parsedReviews);
        }
    } catch (e) {
        reviewsList.innerHTML = '<div class="review-empty-msg">Failed to load reviews.</div>';
    }
}

// Only show reviews for the cafe the user picked; nothing until they choose one.
function applyReviewFilter(parsedReviews) {
    const reviewsList = document.getElementById("reviewsList");
    const filterSelect = document.getElementById("reviewFilterSelect");
    const hint = document.getElementById("reviewFilterHint");
    if (!filterSelect) {
        renderReviewCards(reviewsList, parsedReviews, "No student reviews yet. Be the first to share one!");
        return;
    }
    const selected = filterSelect.value;
    if (!selected) {
        renderReviewCards(reviewsList, [], "");
        if (hint) hint.textContent = "Select a cafe to view its reviews.";
        return;
    }
    const matching = parsedReviews.filter(r => r.cafe.toLowerCase() === selected.toLowerCase());
    renderReviewCards(reviewsList, matching, "No student reviews yet for " + selected + ". Be the first to share one!");
    if (hint) hint.textContent = matching.length === 0
        ? "No reviews yet for " + selected + "."
        : "Showing " + matching.length + (matching.length === 1 ? " review" : " reviews") + " for " + selected + ".";
}

function refreshAllData() {
    loadLiveStatusBoard();
    loadCafesAndReviews();
}

document.getElementById("reviewFilterSelect").addEventListener("change", async () => {
    try {
        const res = await fetch("/api/reviews?t=" + Date.now());
        applyReviewFilter(parseReviewLines(await res.text()));
    } catch (e) {
        document.getElementById("reviewsList").innerHTML = '<div class="review-empty-msg">Failed to load reviews.</div>';
    }
});

// Submit Student Review
document.getElementById("reviewForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const cafe = document.getElementById("cafeSelect").value;
    const rating = document.getElementById("ratingSelect").value;
    const comment = document.getElementById("commentInput").value.trim();
    const postMsg = document.getElementById("reviewPostMsg");

    const body = new URLSearchParams({ cafe, matric: currentUser, rating, comment }).toString();
    const res = await fetch("/api/addReview", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const status = await res.text();

    if (status === "OK") {
        document.getElementById("commentInput").value = "";
        postMsg.textContent = `Review posted for ${cafe}!`;
        postMsg.className = "success";
        postMsg.classList.remove("hidden");
        await loadCafesAndReviews();
    } else {
        postMsg.textContent = status;
        postMsg.className = "error";
        postMsg.classList.remove("hidden");
    }
});

// Admin Feedback Helper
function showAdminFeedback(text, isOk) {
    const el = document.getElementById("adminFeedback");
    el.textContent = text;
    el.className = isOk ? "success" : "error";
    el.classList.remove("hidden");
}

// =========================================================================
// ADMIN AI FEATURE 1: Analyze Stall Reviews (Residential & Faculty Admin)
// =========================================================================
document.getElementById("aiAnalyzeReviewsBtn").addEventListener("click", async () => {
    const btn = document.getElementById("aiAnalyzeReviewsBtn");
    const box = document.getElementById("cafeAiOutputBox");
    const titleEl = document.getElementById("cafeAiOutputTitle");
    const textEl = document.getElementById("cafeAiOutputText");

    btn.disabled = true;
    btn.textContent = "Analyzing Reviews...";
    titleEl.textContent = "AI Student Review Sentiment & Action Plan (" + assignedCafe + ")";
    textEl.textContent = "Reading student ratings and asking Gemini AI...";
    box.classList.remove("hidden");

    try {
        const body = new URLSearchParams({
            cafe: assignedCafe,
            adminUser: currentUser,
            adminPass: currentAdminPass
        }).toString();

        const res = await fetch("/api/admin/ai/reviews", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        const sep = reply.indexOf("|");
        const status = sep !== -1 ? reply.substring(0, sep) : "ERR";
        const content = sep !== -1 ? reply.substring(sep + 1) : reply;

        textEl.textContent = content;
        if (status !== "OK") {
            showAdminFeedback(content, false);
        }
    } catch (err) {
        textEl.textContent = "Failed to reach AI review analyzer: " + err.message;
    } finally {
        btn.disabled = false;
        btn.textContent = "Analyze My Stall's Reviews";
    }
});

// =========================================================================
// ADMIN AI FEATURE 2: Menu & Pricing Optimizer (Residential & Faculty Admin)
// =========================================================================
document.getElementById("aiOptimizePricingBtn").addEventListener("click", async () => {
    const btn = document.getElementById("aiOptimizePricingBtn");
    const box = document.getElementById("cafeAiOutputBox");
    const titleEl = document.getElementById("cafeAiOutputTitle");
    const textEl = document.getElementById("cafeAiOutputText");

    btn.disabled = true;
    btn.textContent = "Optimizing Menu...";
    titleEl.textContent = "AI Menu & Student Budget Pricing Advice (" + assignedCafe + ")";
    textEl.textContent = "Comparing your dish prices against UM student budget trends...";
    box.classList.remove("hidden");

    try {
        const body = new URLSearchParams({
            cafe: assignedCafe,
            adminUser: currentUser,
            adminPass: currentAdminPass
        }).toString();

        const res = await fetch("/api/admin/ai/pricing", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        const sep = reply.indexOf("|");
        const status = sep !== -1 ? reply.substring(0, sep) : "ERR";
        const content = sep !== -1 ? reply.substring(sep + 1) : reply;

        textEl.textContent = content;
        if (status !== "OK") {
            showAdminFeedback(content, false);
        }
    } catch (err) {
        textEl.textContent = "Failed to reach AI pricing optimizer: " + err.message;
    } finally {
        btn.disabled = false;
        btn.textContent = "AI Menu & Pricing Suggestions";
    }
});

// =========================================================================
// ADMIN AI FEATURE 3: Smart Notice & Promo Drafter (Residential & Faculty Admin)
// =========================================================================
document.getElementById("aiDraftNoticeBtn").addEventListener("click", async () => {
    const btn = document.getElementById("aiDraftNoticeBtn");
    const idea = document.getElementById("aiNoticeIdea").value.trim();
    const noteInput = document.getElementById("statusNoteInput");

    if (!idea) {
        showAdminFeedback("Please type your notice idea first (in Malay or English), then click Draft with AI.", false);
        return;
    }

    btn.disabled = true;
    btn.textContent = "Drafting...";

    try {
        const body = new URLSearchParams({
            cafe: assignedCafe,
            scenario: idea,
            adminUser: currentUser,
            adminPass: currentAdminPass
        }).toString();

        const res = await fetch("/api/admin/ai/notice", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        const sep = reply.indexOf("|");
        const status = sep !== -1 ? reply.substring(0, sep) : "ERR";
        const content = sep !== -1 ? reply.substring(sep + 1) : reply;

        if (status === "OK") {
            noteInput.value = content;
            showAdminFeedback("AI drafted your student notice! Click 'Update Live Status' to publish.", true);
        } else {
            showAdminFeedback(content, false);
        }
    } catch (err) {
        showAdminFeedback("Error drafting AI notice: " + err.message, false);
    } finally {
        btn.disabled = false;
        btn.textContent = "Draft with AI";
    }
});

// =========================================================================
// ADMIN AI FEATURE 4: Campus-Wide Dining & Demand Analyzer (High Admin)
// =========================================================================
document.getElementById("aiCampusInsightsBtn").addEventListener("click", async () => {
    const btn = document.getElementById("aiCampusInsightsBtn");
    const box = document.getElementById("highAdminAiOutputBox");
    const textEl = document.getElementById("highAdminAiOutputText");

    btn.disabled = true;
    btn.textContent = "Analyzing All 19 UM Cafes & Student Demand...";
    textEl.textContent = "Aggregating residential & faculty price ranges, ratings, and weekly student budgets...";
    box.classList.remove("hidden");

    try {
        const body = new URLSearchParams({
            adminUser: currentUser,
            adminPass: currentAdminPass
        }).toString();

        const res = await fetch("/api/admin/ai/campus-insights", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        const sep = reply.indexOf("|");
        const status = sep !== -1 ? reply.substring(0, sep) : "ERR";
        const content = sep !== -1 ? reply.substring(sep + 1) : reply;

        textEl.textContent = content;
        if (status !== "OK") {
            showAdminFeedback(content, false);
        }
    } catch (err) {
        textEl.textContent = "Failed to run campus-wide AI analysis: " + err.message;
    } finally {
        btn.disabled = false;
        btn.textContent = "Run Campus-Wide AI Dining Analysis";
    }
});

// =========================================================================
// ADMIN AI FEATURE 5: AI Starter Menu Onboarding Assistant (High Admin)
// =========================================================================
document.getElementById("aiSuggestMenuBtn").addEventListener("click", async () => {
    const btn = document.getElementById("aiSuggestMenuBtn");
    const name = document.getElementById("newCafeName").value.trim();
    const location = document.getElementById("newCafeLocation").value.trim();
    const price = document.getElementById("newCafePrice").value || "6.50";
    const type = document.getElementById("newCafeType").value;

    if (!name || !location) {
        showAdminFeedback("Please enter the new Cafe Name and Campus Location first.", false);
        return;
    }

    btn.disabled = true;
    btn.textContent = "Generating Starter Menu with Gemini AI...";

    try {
        const body = new URLSearchParams({
            name,
            location,
            price,
            type,
            adminUser: currentUser,
            adminPass: currentAdminPass
        }).toString();

        const res = await fetch("/api/admin/ai/suggest-menu", {
            method: "POST",
            headers: { "Content-Type": "application/x-www-form-urlencoded" },
            body
        });
        const reply = await res.text();
        const parts = reply.split("|");

        if (parts[0] === "OK" && parts.length >= 3) {
            document.getElementById("newCafeMenu").value = parts[1];
            document.getElementById("newCafeNote").value = parts[2];
            showAdminFeedback("AI generated a 5-dish starter menu and status note! Review and click 'Add Eatery'.", true);
        } else {
            showAdminFeedback(parts[1] || reply, false);
        }
    } catch (err) {
        showAdminFeedback("Error generating starter menu: " + err.message, false);
    } finally {
        btn.disabled = false;
        btn.textContent = "AI Auto-Suggest Starter Menu & Prices";
    }
});

// Regular Cafe Admin Action 1: Toggle Shop Open / Closed Status
document.getElementById("statusForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const cafe = document.getElementById("adminCafeSelect").value;
    const status = document.getElementById("shopStatusSelect").value;
    const note = document.getElementById("statusNoteInput").value.trim();

    const body = new URLSearchParams({
        cafe,
        status,
        note,
        adminUser: currentUser,
        adminPass: currentAdminPass
    }).toString();

    const res = await fetch("/api/admin/status", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const reply = await res.text();
    if (reply === "OK") {
        document.getElementById("statusNoteInput").value = "";
        showAdminFeedback(`Updated '${cafe}' to ${status} and saved to cafes.txt!`, true);
        refreshAllData();
    } else {
        showAdminFeedback(reply, false);
    }
});

// Regular Cafe Admin Action 2: Add New Menu Item + Dish Price (Auto-Recalculates Range)
document.getElementById("addMenuForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const item = document.getElementById("newMenuItemInput").value.trim();
    const price = document.getElementById("newMenuPriceInput").value;
    const body = new URLSearchParams({
        cafe: assignedCafe,
        item,
        price,
        adminUser: currentUser,
        adminPass: currentAdminPass
    }).toString();

    const res = await fetch("/api/admin/menu/add", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const reply = await res.text();
    const parts = reply.split("|");
    if (parts[0] === "OK") {
        document.getElementById("newMenuItemInput").value = "";
        document.getElementById("newMenuPriceInput").value = "";
        showAdminFeedback(`Added '${item}' (RM${parseFloat(price).toFixed(2)}) — New budget range: RM${parts[1]} – RM${parts[2]}!`, true);
        refreshAllData();
    } else {
        showAdminFeedback(reply, false);
    }
});

// Regular Cafe Admin Action 3: Delete Existing Menu Item (Auto-Recalculates Range)
document.getElementById("deleteMenuForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const item = document.getElementById("deleteMenuSelect").value;
    const body = new URLSearchParams({
        cafe: assignedCafe,
        item,
        adminUser: currentUser,
        adminPass: currentAdminPass
    }).toString();

    const res = await fetch("/api/admin/menu/delete", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const reply = await res.text();
    const parts = reply.split("|");
    if (parts[0] === "OK") {
        showAdminFeedback(`Removed '${formatMenuDisplay(item)}' — Updated budget range: RM${parts[1]} – RM${parts[2]}!`, true);
        refreshAllData();
    } else {
        showAdminFeedback(reply, false);
    }
});

// High Admin Action 1: Add New Eatery
document.getElementById("addCafeForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const body = new URLSearchParams({
        name: document.getElementById("newCafeName").value.trim(),
        location: document.getElementById("newCafeLocation").value.trim(),
        price: document.getElementById("newCafePrice").value,
        type: document.getElementById("newCafeType").value,
        menu: document.getElementById("newCafeMenu").value.trim(),
        note: document.getElementById("newCafeNote").value.trim(),
        newAdminUser: document.getElementById("newAdminUser").value.trim(),
        newAdminPass: document.getElementById("newAdminPass").value.trim(),
        adminUser: currentUser,
        adminPass: currentAdminPass
    }).toString();

    const res = await fetch("/api/admin/add", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const reply = await res.text();
    if (reply === "OK") {
        document.getElementById("addCafeForm").reset();
        showAdminFeedback("New campus eatery added with auto-calculated budget range!", true);
        refreshAllData();
    } else {
        showAdminFeedback(reply, false);
    }
});

// High Admin Action 2: Delete Eatery
document.getElementById("deleteCafeForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const cafe = document.getElementById("deleteCafeSelect").value;
    const body = new URLSearchParams({
        cafe,
        adminUser: currentUser,
        adminPass: currentAdminPass
    }).toString();

    const res = await fetch("/api/admin/delete", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body
    });
    const reply = await res.text();
    if (reply === "OK") {
        showAdminFeedback(`Removed '${cafe}' from campus directory!`, true);
        refreshAllData();
    } else {
        showAdminFeedback(reply, false);
    }
});