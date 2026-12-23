(() => {
  // Keyboard shortcut: press "D" to open releases / download
  document.addEventListener('keydown', (e) => {
    if (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA') return;
    if (e.key === 'd' || e.key === 'D') {
      const btn = document.getElementById('top-download-btn');
      if (btn) btn.click();
    }
  });

  // Click package ID to copy
  const pkgCopy = document.getElementById('pkg-copy');
  if (pkgCopy) {
    pkgCopy.addEventListener('click', () => {
      navigator.clipboard?.writeText('org.auragram.messenger').catch(() => {});
      const orig = pkgCopy.textContent;
      pkgCopy.textContent = 'Copied: org.auragram.messenger';
      setTimeout(() => { pkgCopy.textContent = orig; }, 1600);
    });
  }

  // Segmented view switcher (Modules / Privacy Specs / Build & Verify)
  const segBtns = document.querySelectorAll('.seg-btn');
  const viewPanes = document.querySelectorAll('.view-pane');
  const filterBar = document.getElementById('filter-bar');

  segBtns.forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = btn.dataset.view;
      segBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle('active', active);
        b.setAttribute('aria-selected', String(active));
      });
      viewPanes.forEach((pane) => {
        pane.classList.toggle('active', pane.id === `view-${target}`);
      });
      if (filterBar) {
        filterBar.style.display = target === 'modules' ? 'grid' : 'none';
      }
    });
  });

  // 5-Column Category Filter Bar
  const filterCells = document.querySelectorAll('.filter-cell');
  const frameCards = document.querySelectorAll('.frame-card');

  filterCells.forEach((cell) => {
    cell.addEventListener('click', () => {
      const filter = cell.dataset.filter;
      filterCells.forEach((c) => c.classList.toggle('active', c === cell));
      frameCards.forEach((card) => {
        const show = filter === 'all' || card.dataset.category === filter;
        card.classList.toggle('hidden', !show);
      });
    });
  });

  // Copy build commands
  const copyBuildBtn = document.getElementById('copy-build-cmd');
  const buildCmd = document.getElementById('build-cmd');
  if (copyBuildBtn && buildCmd) {
    copyBuildBtn.addEventListener('click', () => {
      navigator.clipboard?.writeText(buildCmd.textContent.trim()).catch(() => {});
      copyBuildBtn.textContent = 'Copied ✓';
      setTimeout(() => { copyBuildBtn.textContent = 'Copy'; }, 1600);
    });
  }

  // Interactive Shield Simulator
  const simData = {
    dm: {
      cls: 'safe',
      pill: 'PERSONAL DM • DIRECT & PRIVATE',
      title: '1-on-1 conversations never leave Telegram',
      desc: 'Personal chats with contacts and family bypass AI screening completely. Photos, videos, voice notes, and files load natively with zero added latency.',
      log: '&gt; route: dialog_id &gt; 0 (personal DM)\n&gt; ai_shield: BYPASSED (100% private)\n&gt; status: ✓ full media enabled'
    },
    'safe-photo': {
      cls: 'safe',
      pill: 'UNVERIFIED GROUP • 0 API CALLS',
      title: 'Zero API exhaustion while scrolling',
      desc: 'Instead of wasting API limits scanning thousands of individual photos, AuraGram keeps unverified public groups in clean text-only mode with zero Gemini calls until you explicitly trust a group.',
      log: '&gt; route: unverified public channel\n&gt; gemini_calls_while_scrolling: 0\n&gt; media: paused cleanly • group avatar loaded normally'
    },
    'filtered-photo': {
      cls: 'filtered',
      pill: 'AI AUDIT • RESTRICTED',
      title: 'Unsafe groups fail the 10-message Gemini audit immediately',
      desc: 'When Trust is requested on an unsafe group, Gemini 2.5 Flash-Lite evaluates its title, description, and latest 10 messages in 1 single request—denying trust and restricting the group immediately.',
      log: '&gt; action: user tapped Trust Group (24h)\n&gt; gemini_audit(latest_10_msgs): UNSAFE\n&gt; verdict: 🔒 trust denied • 24h cooldown NOT granted'
    },
    'join-check': {
      cls: 'guard',
      pill: 'PRE-JOIN VERIFICATION',
      title: 'Community links audited before joining',
      desc: 'Before joining a public channel or invite link, AuraGram inspects the title, description, and latest 12 messages with Gemini AI. Safe communities open immediately under photo screening.',
      log: '&gt; link: t.me/android_engineering\n&gt; inspect: title + bio + 12 recent messages\n&gt; verdict: ✓ SAFE to join (photos AI-screened, videos paused)'
    },
    'trust-24h': {
      cls: 'guard',
      pill: 'AI VERIFIED (24H) • EDU FALLBACK • 48H',
      title: '1 AI audit (24h) + offline STEM auto-approve + 48h fallback',
      desc: 'Gemini audits the latest 10 messages in 1 call (24h server-clock cooldown if safe). If Gemini is offline or rate-limited, our 35,000+ Combined Maths, Physics, ICT & Revision 2026/27 keyword engine auto-approves study groups, while other clean groups unlock via a 48-hour server-clock cooldown.',
      log: '&gt; target: "2026 Combined Maths Revision" (-1001928374)\n&gt; gemini_audit: offline fallback → matched 35k+ STEM dict\n&gt; verdict: ✓ study group auto-approved (other clean chats: 48h cooldown)'
    }
  };

  const simItems = document.querySelectorAll('.sim-item');
  const simConsole = document.getElementById('sim-console');

  function renderSim(key) {
    const d = simData[key];
    if (!d || !simConsole) return;
    simConsole.innerHTML = `
      <div>
        <span class="sim-pill ${d.cls}">${d.pill}</span>
        <h3>${d.title}</h3>
        <p>${d.desc}</p>
      </div>
      <div class="sim-log">${d.log.replace(/\n/g, '<br/>')}</div>
    `;
  }

  simItems.forEach((item) => {
    item.addEventListener('click', () => {
      simItems.forEach((i) => i.classList.remove('active'));
      item.classList.add('active');
      renderSim(item.dataset.sim);
    });
  });

  renderSim('dm');
})();
