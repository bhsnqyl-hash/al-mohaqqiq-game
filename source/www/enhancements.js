(() => {
  'use strict';
  const $ = (s, root=document) => root.querySelector(s);
  const root = document.documentElement;
  root.classList.add('mohaqqiq-enhanced');

  // Prevent accidental text selection and the Android copy/select popup.
  document.addEventListener('selectstart', e => e.preventDefault());
  document.addEventListener('contextmenu', e => e.preventDefault());
  document.addEventListener('dragstart', e => e.preventDefault());

  // Original procedural audio: no copyrighted soundtrack or external downloads.
  let audioCtx = null, muted = localStorage.getItem('mohaqqiq-muted') === '1';
  function tone(freq, duration, type='sine', gain=0.035, delay=0) {
    if (muted) return;
    try {
      audioCtx ||= new (window.AudioContext || window.webkitAudioContext)();
      if (audioCtx.state === 'suspended') audioCtx.resume();
      const osc = audioCtx.createOscillator(), amp = audioCtx.createGain();
      osc.type = type; osc.frequency.setValueAtTime(freq, audioCtx.currentTime + delay);
      amp.gain.setValueAtTime(0.0001, audioCtx.currentTime + delay);
      amp.gain.exponentialRampToValueAtTime(gain, audioCtx.currentTime + delay + .04);
      amp.gain.exponentialRampToValueAtTime(0.0001, audioCtx.currentTime + delay + duration);
      osc.connect(amp); amp.connect(audioCtx.destination);
      osc.start(audioCtx.currentTime + delay); osc.stop(audioCtx.currentTime + delay + duration + .03);
    } catch (_) {}
  }
  function effect(kind='tap') {
    if (kind==='evidence') { tone(520,.18,'triangle',.045); tone(780,.28,'triangle',.035,.12); }
    else if (kind==='case') { tone(110,.45,'sawtooth',.025); tone(165,.6,'triangle',.03,.2); tone(220,.8,'sine',.025,.42); }
    else if (kind==='open') { tone(330,.12,'sine',.025); tone(440,.18,'sine',.025,.08); }
    else { tone(260,.07,'square',.012); }
  }
  function musicCue() {
    if (muted) return;
    // Short restrained ceremonial motif; generated locally with Web Audio.
    [[110,0],[164.81,.35],[220,.7],[164.81,1.15],[146.83,1.55]].forEach(([f,t])=>tone(f,.7,'triangle',.018,t));
  }
  const audioButton = document.createElement('button');
  audioButton.className='sound-toggle'; audioButton.type='button';
  audioButton.textContent=muted?'🔇 الصوت مكتوم':'🔊 تشغيل الصوت';
  audioButton.setAttribute('aria-label','تبديل الموسيقى والمؤثرات');
  document.body.appendChild(audioButton);
  audioButton.addEventListener('click',()=>{
    muted=!muted; localStorage.setItem('mohaqqiq-muted',muted?'1':'0');
    audioButton.textContent=muted?'🔇 الصوت مكتوم':'🔊 تشغيل الصوت';
    if(!muted){effect('open');musicCue();}
  });

  // A procedurally assembled investigation board. Each new file changes its cast,
  // setting, evidence clues and central mystery while preserving the player's save.
  const generated = JSON.parse(localStorage.getItem('mohaqqiq-generated-cases')||'[]');
  const settings = ['متحف المدينة','محطة القطار','مكتبة النهر','مبنى البلدية','مركز البريد','مخزن الآثار','قاعة المعارض'];
  const mysteries = ['اختفاء سجل قديم','رسالة مجهولة المصدر','تبديل وثيقة رسمية','ضياع مفتاح الأرشيف','اختفاء صندوق محفوظات','تسريب موعد اجتماع'];
  const firstNames = ['آدم','سليم','مروان','نور','ليان','حيدر','رنا','يوسف','دانا','كرم','سارة','قاسم'];
  const surnames = ['التميمي','العبيدي','الهاشمي','الجبوري','الكعبي','السامرائي','النجفي','الربيعي'];
  const roles = ['موظف الاستقبال','مسؤول الصيانة','باحثة في الأرشيف','حارس المبنى','مراجع','مدير القسم','عامل توصيل'];
  const cluePool = ['إيصال يحمل توقيتاً غير متوقع','سجل دخول يحتاج إلى مراجعة','ملاحظة بخط غير معروف','شهادة شاهد لا تتطابق مع الوقت','صورة لممر المبنى','نسخة من جدول المناوبة','مفتاح احتياطي مسجل'];
  const pick = a => a[Math.floor(Math.random()*a.length)];
  function makeCase(){
    const people = Array.from({length:3},()=>({name:pick(firstNames)+' '+pick(surnames),role:pick(roles)}));
    const clues = [...cluePool].sort(()=>Math.random()-.5).slice(0,4);
    const item={id:'case-'+Date.now()+'-'+Math.floor(Math.random()*9999),title:pick(mysteries),place:pick(settings),people,clues,created:new Date().toLocaleDateString('ar-IQ'),status:'قضية جديدة'};
    generated.unshift(item); localStorage.setItem('mohaqqiq-generated-cases',JSON.stringify(generated.slice(0,60)));
    return item;
  }
  function renderCases(){
    const section=$('#files'); if(!section) return;
    let board=$('#generatedCaseBoard');
    if(!board){board=document.createElement('div');board.id='generatedCaseBoard';board.className='generated-board';section.appendChild(board);}
    board.innerHTML='<div class="section-head"><div><small>ملفات متجددة</small><h2>قضايا إضافية</h2></div><span class="pill">توليد متنوع</span></div><button class="primary full" id="generateCase">＋ إنشاء قضية جديدة</button>'+
      (generated.length?generated.map((c,i)=>'<article class="generated-case"><div class="case-icon">🗃️</div><div><b>'+c.title+'</b><p>الموقع: '+c.place+' · '+c.created+'</p><small>'+c.people.map(p=>p.name+' — '+p.role).join(' | ')+'</small><details><summary>فتح ملف القضية</summary><p><b>خيوط أولية:</b></p><ul>'+c.clues.map(x=>'<li>'+x+'</li>').join('')+'</ul><p>قارن المعلومات، دوّن ملاحظاتك، ولا تتسرع في استنتاجك.</p></details></div></article>').join(''):'<p class="empty-cases">أنشئ قضية جديدة لفتح ملف مختلف بشخصيات وأدلة أولية متغيرة.</p>');
    $('#generateCase').addEventListener('click',()=>{makeCase();renderCases();effect('case');});
  }
  const filesButtonObserver = new MutationObserver(()=>{if($('#files')?.classList.contains('active'))renderCases();});
  const files=$('#files'); if(files){filesButtonObserver.observe(files,{attributes:true,attributeFilter:['class']});renderCases();}

  document.addEventListener('click',e=>{
    const b=e.target.closest('button'); if(!b || b.classList.contains('sound-toggle')) return;
    if(b.id==='generateCase') return;
    if(b.dataset.clue) effect('evidence');
    else if(b.dataset.go || b.dataset-location || b.dataset-person || b.id==='continueBtn' || b.id==='startCase') effect('open');
    else effect('tap');
  },true);

  // Unlock sound only after the first intentional interaction (mobile autoplay rules).
  let welcomed=false;
  document.addEventListener('pointerdown',()=>{if(!welcomed&&!muted){welcomed=true;musicCue();}},{once:true});
})();
