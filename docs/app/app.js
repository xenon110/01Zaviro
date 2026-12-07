(function () {
  const STORAGE_KEY = "zaviro_pwa_state_v1";
  const CIRCUMFERENCE = 2 * Math.PI * 94;

  function todayKey(offsetDays = 0) {
    const d = new Date();
    d.setDate(d.getDate() + offsetDays);
    return d.toISOString().slice(0, 10);
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) return JSON.parse(raw);
    } catch (_) {}
    return {
      goals: { focusMinutes: 90, distractLimit: 45 },
      days: {}
    };
  }

  function saveState() {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  }

  function getDay(key = todayKey()) {
    if (!state.days[key]) {
      state.days[key] = { focusMins: 0, distractMins: 0, resisted: 0, logs: [] };
    }
    return state.days[key];
  }

  let state = loadState();
  let presetMins = 25;
  let remainingSec = presetMins * 60;
  let totalSec = presetMins * 60;
  let timerId = null;

  // Elements
  const timerDisplay = document.getElementById("timerDisplay");
  const timerStatus = document.getElementById("timerStatus");
  const timerRing = document.getElementById("timerRing");
  const startPauseBtn = document.getElementById("startPauseBtn");
  const resetTimerBtn = document.getElementById("resetTimerBtn");

  // Service worker registration
  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  }

  // Show iOS Safari install banner if not standalone
  const isStandalone = window.matchMedia("(display-mode: standalone)").matches || window.navigator.standalone === true;
  const isIOS = /iPhone|iPad|iPod/i.test(navigator.userAgent);
  const banner = document.getElementById("iosInstallBanner");
  if (!isStandalone && isIOS) {
    banner.classList.remove("hidden");
  }
  document.getElementById("dismissInstallBtn").addEventListener("click", () => {
    banner.classList.add("hidden");
  });

  // Today's date label
  document.getElementById("todayDateLabel").textContent = new Date().toLocaleDateString(undefined, {
    weekday: "short",
    month: "short",
    day: "numeric"
  });

  // Bottom navigation
  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.dataset.tab;
      document.querySelectorAll(".nav-btn").forEach((b) => b.classList.toggle("active", b === btn));
      document.querySelectorAll(".tab-panel").forEach((p) => p.classList.toggle("active", p.id === "tab-" + target));
      renderAll();
    });
  });

  // Presets
  document.querySelectorAll("#presetRow .chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      if (timerId) return;
      document.querySelectorAll("#presetRow .chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      presetMins = Number(chip.dataset.mins);
      totalSec = presetMins * 60;
      remainingSec = totalSec;
      timerStatus.textContent = "Ready to focus";
      renderTimer();
    });
  });

  function renderTimer() {
    const mins = Math.floor(remainingSec / 60);
    const secs = remainingSec % 60;
    timerDisplay.textContent = String(mins).padStart(2, "0") + ":" + String(secs).padStart(2, "0");
    const progress = totalSec > 0 ? (totalSec - remainingSec) / totalSec : 0;
    timerRing.style.strokeDasharray = String(CIRCUMFERENCE);
    timerRing.style.strokeDashoffset = String(CIRCUMFERENCE * (1 - progress));
    timerRing.style.stroke = timerId ? "#22C55E" : "#F97316";
  }

  function completeFocusSession() {
    clearInterval(timerId);
    timerId = null;
    startPauseBtn.textContent = "Start Focus";
    timerStatus.textContent = "Session complete!";
    addLog("focus", presetMins, presetMins + "m Focus Block");
    remainingSec = totalSec;
    renderAll();
    if ("Notification" in window && Notification.permission === "granted") {
      new Notification("zaviro Focus Complete", { body: "Great job! +" + presetMins + "m added." });
    }
  }

  startPauseBtn.addEventListener("click", () => {
    if ("Notification" in window && Notification.permission === "default") {
      Notification.requestPermission().catch(() => {});
    }
    if (timerId) {
      clearInterval(timerId);
      timerId = null;
      startPauseBtn.textContent = "Resume Focus";
      timerStatus.textContent = "Paused";
      renderTimer();
      return;
    }
    startPauseBtn.textContent = "Pause";
    timerStatus.textContent = "Stay locked in";
    timerId = setInterval(() => {
      remainingSec -= 1;
      if (remainingSec <= 0) {
        completeFocusSession();
      } else {
        renderTimer();
      }
    }, 1000);
    renderTimer();
  });

  resetTimerBtn.addEventListener("click", () => {
    if (timerId) {
      clearInterval(timerId);
      timerId = null;
    }
    remainingSec = totalSec;
    startPauseBtn.textContent = "Start Focus";
    timerStatus.textContent = "Ready to focus";
    renderTimer();
  });

  function addLog(type, mins, label) {
    const day = getDay();
    if (type === "focus") day.focusMins += mins;
    if (type === "distract") day.distractMins += mins;
    if (type === "resist") day.resisted += 1;
    day.logs.unshift({
      type,
      mins,
      label,
      time: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
    });
    saveState();
    renderAll();
  }

  document.getElementById("resistedBtn").addEventListener("click", () => addLog("resist", 0, "Resisted urge"));
  document.getElementById("slippedBtn").addEventListener("click", () => addLog("distract", 5, "Quick distraction"));

  document.querySelectorAll(".quick-tile").forEach((tile) => {
    tile.addEventListener("click", () => {
      addLog(tile.dataset.type, Number(tile.dataset.mins), tile.dataset.label);
    });
  });

  document.getElementById("clearTodayBtn").addEventListener("click", () => {
    state.days[todayKey()] = { focusMins: 0, distractMins: 0, resisted: 0, logs: [] };
    saveState();
    renderAll();
  });

  document.getElementById("saveGoalsBtn").addEventListener("click", () => {
    const f = Math.max(15, Number(document.getElementById("focusGoalInput").value) || 90);
    const d = Math.max(10, Number(document.getElementById("distractLimitInput").value) || 45);
    state.goals = { focusMinutes: f, distractLimit: d };
    saveState();
    renderAll();
    const msg = document.getElementById("goalsSavedMsg");
    msg.classList.remove("hidden");
    setTimeout(() => msg.classList.add("hidden"), 2000);
  });

  function calcScore(day) {
    const total = day.focusMins + day.distractMins;
    if (total === 0 && day.resisted === 0) return null;
    const raw = Math.round(60 + (day.focusMins * 0.6) + (day.resisted * 5) - (day.distractMins * 0.8));
    return Math.max(10, Math.min(100, raw));
  }

  function calcStreak() {
    let streak = 0;
    for (let i = 0; i < 30; i++) {
      const d = state.days[todayKey(-i)];
      if (d && d.focusMins > 0) streak += 1;
      else if (i > 0) break;
    }
    return streak;
  }

  function renderAll() {
    const day = getDay();
    const score = calcScore(day);

    document.getElementById("headerScorePill").textContent = "Score: " + (score === null ? "--" : score);
    document.getElementById("focusedTodayVal").textContent = day.focusMins + "m";
    document.getElementById("distractionsTodayVal").textContent = day.distractMins + "m";
    document.getElementById("resistedTodayVal").textContent = String(day.resisted);

    // Activity list
    const list = document.getElementById("activityList");
    if (day.logs.length === 0) {
      list.innerHTML = '<div class="muted-text" style="margin:0">No activity logged yet today.</div>';
    } else {
      list.innerHTML = day.logs.slice(0, 20).map((item) => {
        const cls = item.type === "distract" ? "tag-orange" : "tag-green";
        const val = item.type === "resist" ? "+1 resist" : (item.type === "focus" ? "+" + item.mins + "m" : "-" + item.mins + "m");
        return `<div class="activity-item"><span>${item.label} <small style="color:var(--muted)">(${item.time})</small></span><span class="${cls}">${val}</span></div>`;
      }).join("");
    }

    // Insights
    document.getElementById("insightsScore").textContent = score === null ? "--" : String(score);
    document.getElementById("streakBadge").textContent = calcStreak() + "d Streak";
    const pct = Math.min(100, Math.round((day.focusMins / state.goals.focusMinutes) * 100));
    document.getElementById("goalProgressFill").style.width = pct + "%";
    document.getElementById("goalProgressLabel").textContent = `${day.focusMins} / ${state.goals.focusMinutes}m daily focus goal (${pct}%)`;

    const tipEl = document.getElementById("coachTip");
    if (day.focusMins === 0) {
      tipEl.textContent = "Start one 25-minute focus block to build momentum.";
    } else if (day.distractMins > state.goals.distractLimit) {
      tipEl.textContent = "Distractions passed your daily limit. Try a 15m Sprint with phone face-down.";
    } else {
      tipEl.textContent = "Strong balance today! Keep protecting your focus blocks.";
    }

    // 7-day bars
    const weekEl = document.getElementById("weekBars");
    let barsHtml = "";
    for (let i = 6; i >= 0; i--) {
      const k = todayKey(-i);
      const d = state.days[k] || { focusMins: 0, distractMins: 0 };
      const gH = Math.min(80, Math.max(4, Math.round((d.focusMins / 90) * 80)));
      const oH = Math.min(80, Math.max(4, Math.round((d.distractMins / 90) * 80)));
      const lbl = new Date(k + "T12:00:00").toLocaleDateString(undefined, { weekday: "narrow" });
      barsHtml += `<div class="day-col"><div class="bar-pair"><div class="bar-g" style="height:${gH}px"></div><div class="bar-o" style="height:${oH}px"></div></div><div class="day-lbl">${lbl}</div></div>`;
    }
    weekEl.innerHTML = barsHtml;

    // Goals inputs
    document.getElementById("focusGoalInput").value = state.goals.focusMinutes;
    document.getElementById("distractLimitInput").value = state.goals.distractLimit;

    renderTimer();
  }

  renderAll();
})();
