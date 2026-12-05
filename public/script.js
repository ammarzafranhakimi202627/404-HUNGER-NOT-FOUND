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
        aliases: ["he & she", "he and she", "perpustakaan utama"],
        img: "images/he and she cofee.jpeg",
        mapQuery: "He & She Coffee Universiti Malaya"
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
        text.split("\n").forEach(line => {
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

// Student Budget & AI Finder + Photo + Map + Filtered Student Reviews
document.getElementById("finderForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const weeklyBudget = weeklyBudgetInput.value;
    const mealsPerDay = mealsPerDayInput.value;
    const preference = document.getElementById("prefInput").value.trim();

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
        const url = `/api/recommend?matric=${encodeURIComponent(currentUser)}&weeklyBudget=${encodeURIComponent(weeklyBudget)}&mealsPerDay=${encodeURIComponent(mealsPerDay)}&preference=${encodeURIComponent(preference)}&t=${Date.now()}`;
        const res = await fetch(url);
        const text = await res.text();
        const parts = text.split("###SPLIT###");

        if (parts[0] === "OK") {
            matchedOutput.textContent = parts[1];
            aiOutput.textContent = parts[2];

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
                matched: parts[1],
                advice: parts[2]
            };
        } else {
            matchedOutput.textContent = parts[1] || text;
            aiOutput.textContent = "Adjust your weekly budget, meals per day, or food preference and try again.";
            recommendedCafeCard.classList.add("hidden");
            selectedCafeReviewsBox.classList.add("hidden");
            saveReportBtn.classList.add("hidden");
            lastSearchState = null;
        }
    } catch (err) {
        matchedOutput.textContent = "Failed to connect to Java backend.";
        aiOutput.textContent = err.message;
        recommendedCafeCard.classList.add("hidden");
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
async function loadCafesAndReviews() {
    const reviewsList = document.getElementById("reviewsList");
    const reviewCountBadge = document.getElementById("reviewCountBadge");

    try {
        const cafesRes = await fetch("/api/cafes?t=" + Date.now());
        const cafesText = await cafesRes.text();
        const names = cafesText ? cafesText.split("|") : [];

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
        renderReviewCards(reviewsList, parsedReviews, "No student reviews yet. Be the first to share one!");
    } catch (e) {
        reviewsList.innerHTML = '<div class="review-empty-msg">Failed to load reviews.</div>';
    }
}

function refreshAllData() {
    loadLiveStatusBoard();
    loadCafesAndReviews();
}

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
    const scenario = document.getElementById("aiNoticeScenario").value;
    const noteInput = document.getElementById("statusNoteInput");

    btn.disabled = true;
    btn.textContent = "Drafting...";

    try {
        const body = new URLSearchParams({
            cafe: assignedCafe,
            scenario,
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