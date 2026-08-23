import React, { useEffect, useMemo, useState } from 'react';
import { createRoot } from 'react-dom/client';

const demoTypes = [
  { id: 1, name: '食堂平替', icon: './imgs/types/ms.png' },
  { id: 2, name: '自习咖啡', icon: './imgs/types/qzyl.png' },
  { id: 3, name: '宿舍放松', icon: './imgs/types/spa.png' },
  { id: 4, name: '社团夜宵', icon: './imgs/types/jiuba.png' },
  { id: 5, name: '运动搭子', icon: './imgs/types/jsyd.png' }
];

const demoBlogs = [
  { id: 101, title: '东门这家面包房，晚八点后学生证还有隐藏折扣', tag: '省钱情报', area: '校园东门 · 步行 8 分钟', liked: 1286, name: '隔壁宿舍小林', time: '32 分钟前', icon: './imgs/icons/icon1.jpg', img: './imgs/blogs/2/1/7b31a5da-4ee3-4c9e-a38a-2dbc8de0345a.jpg', summary: '课程表塞得很满，也值得留一小时给刚出炉的面包和朋友。' },
  { id: 102, title: '图书馆闭馆以后，校园边这条散步路线刚刚好', tag: '校园散步', area: '南门 · 河畔绿道', liked: 968, name: '阿久散步中', time: '1 小时前', icon: './imgs/icons/user5-icon.png', img: './imgs/blogs/7/1/6f4c2442-1d3b-436f-8d49-cc704f9f0bf8.jpg' },
  { id: 103, title: '人均 48 的宿舍聚餐，热气腾腾还不用排长队', tag: '同学聚餐', area: '西门 · 大学城', liked: 742, name: '小满同学', time: '2 小时前', icon: './imgs/icons/kkjtbcr.jpg', img: './imgs/blogs/4/7/863cc302-d150-420d-a596-b16e9232a1a6.jpg' },
  { id: 104, title: '周末不出远门：校园周边半日松弛计划', tag: '校园散步', area: '北门 · 青年街区', liked: 635, name: '校园搭子编辑部', time: '3 小时前', icon: './imgs/icons/default-icon.png', img: './imgs/blogs/14/3/52b290eb-8b5d-403b-8373-ba0bb856d18e.jpg' }
];

const demoRecommendation = {
  campusName: '示例大学',
  preferenceSource: 'RULE_DEMO',
  strategy: '校内商户硬条件过滤 → 画像与场景加权排序 → 公开网页探店补充',
  profileApplied: true,
  interpretedPreference: { cuisines: ['火锅'], tastes: ['清淡', '热食'], avoidIngredients: ['辣椒'], maxPrice: 60, maxDistanceKm: 2, scene: '聚餐' },
  recommendations: [
    { matchScore: 92.6, distanceKm: 0.8, reason: '符合热食和聚餐偏好，人均约 52 元，在预算内', matchedTags: ['热食', '聚餐'], shop: { id: 1001, name: '东门小火锅', area: '校园东门', address: '大学城青年街 18 号', avgPrice: 52, score: 47, sold: 3280, images: './imgs/blogs/4/7/863cc302-d150-420d-a596-b16e9232a1a6.jpg' } },
    { matchScore: 87.4, distanceKm: 1.2, reason: '适合多人聊天，学生套餐在人均预算内', matchedTags: ['同学聚餐', '学生套餐'], shop: { id: 1002, name: '青禾小馆', area: '校园西门', address: '学府路 26 号', avgPrice: 46, score: 46, sold: 2180, images: './imgs/blogs/2/1/7b31a5da-4ee3-4c9e-a38a-2dbc8de0345a.jpg' } },
    { matchScore: 81.8, distanceKm: 1.7, reason: '出餐快、口味可选，适合下课后聚餐', matchedTags: ['清淡可选', '出餐快'], shop: { id: 1003, name: '巷口砂锅', area: '大学城', address: '学院路 9 号', avgPrice: 38, score: 45, sold: 1960, images: './imgs/blogs/14/3/52b290eb-8b5d-403b-8373-ba0bb856d18e.jpg' } }
  ],
  webDiscovery: { available: false, summary: '当前展示校内商户库的演示结果。启动后端并配置 OPENAI_API_KEY 后，可检索公开探店网页，并在这里展示可点击来源。', sources: [] }
};

const quickPrompts = ['宿舍夜宵，人均30', '社团聚餐，不吃辣', '约会探店，安静好聊天', '减脂一人食，2公里内'];

function Brand({ footer = false }) {
  return <a className={`brand ${footer ? 'footer-brand' : ''}`} href="./index.html"><span className="brand-mark">搭</span><span><b>校园搭子</b><small>CAMPUS MATE</small></span></a>;
}

function PreferenceTags({ preference = {} }) {
  const tags = [
    ...(preference.cuisines || []), ...(preference.tastes || []),
    ...(preference.avoidIngredients || []).map(value => `不吃${value}`),
    preference.maxPrice && `人均 ≤ ¥${preference.maxPrice}`,
    preference.maxDistanceKm && `${preference.maxDistanceKm} km 内`, preference.scene, preference.dietaryGoal
  ].filter(Boolean);
  return <div className="preference-tags">{tags.map((tag, index) => <span key={`${tag}-${index}`}>{tag}</span>)}</div>;
}

function HomeApp() {
  const [types, setTypes] = useState(demoTypes);
  const [blogs, setBlogs] = useState(demoBlogs);
  const [keyword, setKeyword] = useState('');
  const [filter, setFilter] = useState('全部');
  const [toast, setToast] = useState('');
  const [campusName, setCampusName] = useState('示例大学');
  const [city, setCity] = useState('杭州');
  const [aiQuery, setAiQuery] = useState('下课后四个人聚餐，想吃热乎的，不吃辣，人均60，学校附近2公里内');
  const [recommendation, setRecommendation] = useState(demoRecommendation);
  const [loading, setLoading] = useState(false);
  const [demoMode, setDemoMode] = useState(true);
  const hotTags = ['省钱情报', '校园散步', '同学聚餐'];

  useEffect(() => {
    fetch('/api/shop-type/list').then(r => r.ok ? r.json() : Promise.reject()).then(data => {
      const list = data.data || data;
      if (Array.isArray(list) && list.length) setTypes(list.slice(0, 5).map(item => ({ ...item, icon: `./imgs/${item.icon}` })));
    }).catch(() => {});
    fetch('/api/blog/hot?current=1').then(r => r.ok ? r.json() : Promise.reject()).then(data => {
      const list = data.data || data;
      if (Array.isArray(list) && list.length) setBlogs(list.slice(0, 4).map(item => ({ ...item, img: item.images?.split(',')[0], tag: item.tag || '校园发现' })));
    }).catch(() => {});
  }, []);

  const filteredBlogs = useMemo(() => blogs.filter(blog =>
    (filter === '全部' || blog.tag === filter) && (!keyword || `${blog.title}${blog.area || ''}`.includes(keyword))
  ), [blogs, filter, keyword]);

  const notify = message => { setToast(message); window.setTimeout(() => setToast(''), 2200); };
  const search = value => { if (value !== undefined) setKeyword(value); notify((value || keyword) ? `正在校园内容里搜索“${value || keyword}”` : '输入一个想去的地方吧'); };
  const toggleLike = (event, blog) => {
    event.stopPropagation();
    setBlogs(items => items.map(item => item.id === blog.id ? { ...item, isLike: !item.isLike, liked: Number(item.liked || 0) + (item.isLike ? -1 : 1) } : item));
    if (blog.id < 100) fetch(`/api/blog/like/${blog.id}`, { method: 'PUT' }).catch(() => {});
  };
  const recommend = async () => {
    if (!aiQuery.trim()) return notify('先告诉 AI 你现在想吃什么、预算多少');
    setLoading(true);
    try {
      const response = await fetch('/api/ai/campus/recommendations', {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'X-Device-Id': 'campus-web-demo' },
        body: JSON.stringify({ query: aiQuery, campusName, city, limit: 6, includeWeb: true })
      });
      if (!response.ok) throw new Error('服务暂不可用');
      const result = await response.json();
      if (result.success === false) throw new Error(result.errorMsg || '推荐失败');
      setRecommendation(result.data || result);
      setDemoMode(false);
      notify('已结合你的需求生成推荐');
    } catch (error) {
      setRecommendation({ ...demoRecommendation, campusName });
      setDemoMode(true);
      notify('后端未启动，已展示可交互演示数据');
    } finally { setLoading(false); }
  };
  const openRecommendation = shop => {
    if (!shop?.id) return;
    fetch(`/api/ai/campus/recommendations/${shop.id}/click`, { method: 'POST', headers: { 'X-Device-Id': 'campus-web-demo' } }).catch(() => {});
    if (Number(shop.id) < 1000) location.href = `./shop-detail.html?id=${shop.id}`;
    else notify(`已记录你对“${shop.name}”感兴趣`);
  };

  return <>
    <header className="site-header"><Brand /><nav className="main-nav"><a className="active" href="#discover">校园发现</a><a href="#ai-guide">AI 找店</a><a href="#inspiration">探店情报</a><a href="./analytics.html">运营看板</a></nav><div className="header-actions"><button className="location-button"><span className="pin">●</span> {city} · {campusName} <span>⌄</span></button><button className="avatar-button" onClick={() => location.href='./info.html'}>同</button></div></header>
    <main>
      <section className="hero" id="discover"><div className="hero-copy"><p className="eyebrow">YOUR CAMPUS · YOUR DAILY LIFE</p><h1>把校园附近，<br/><em>过成自己的主场。</em></h1><p className="hero-intro">从食堂平替、社团聚餐到周末探店，用真实行为数据理解学生需求，让 AI 帮你从校内商户和公开攻略里找到更合适的选择。</p><div className="search-shell"><span className="search-icon">⌕</span><input value={keyword} onChange={e => setKeyword(e.target.value)} onKeyDown={e => e.key === 'Enter' && search()} placeholder="搜店铺、校园攻略、活动或生活服务"/><button onClick={() => search()}>搜校园</button></div><div className="quick-links"><span>同学们在搜</span>{hotTags.map(tag => <button key={tag} onClick={() => search(tag)}># {tag}</button>)}</div></div><div className="hero-visual"><figure className="hero-photo"><img src="./imgs/blogs/2/1/7b31a5da-4ee3-4c9e-a38a-2dbc8de0345a.jpg" alt="校园周边生活"/><figcaption><span>本周校园编辑选择</span><b>下课以后，和搭子去吃一顿热乎的</b></figcaption></figure><div className="floating-note"><span>今日发现</span><strong>26</strong><small>条同学情报</small></div><div className="sun-shape"/></div></section>

      <section className="ai-section" id="ai-guide">
        <div className="ai-heading"><div><p className="eyebrow">AI CAMPUS GUIDE · CODEX BUILT</p><h2>说人话，就能找到适合你的那一家</h2><p>AI 负责理解需求与检索公开信息；预算、距离、评分和偏好由可解释规则排序，推荐结果保留来源，方便你自己核实。</p></div><span className="ai-badge"><i/> AI 推荐实验室</span></div>
        <div className="ai-workbench">
          <aside className="ai-form">
            <label>我的学校<input value={campusName} onChange={e => setCampusName(e.target.value)} placeholder="输入学校名称"/></label>
            <label>所在城市<input value={city} onChange={e => setCity(e.target.value)} placeholder="城市"/></label>
            <label className="query-label">这次想找什么？<textarea value={aiQuery} onChange={e => setAiQuery(e.target.value)} rows="5" placeholder="例如：刚下课，两个人，人均 50，不吃辣，想找适合聊天的店"/></label>
            <div className="prompt-chips">{quickPrompts.map(prompt => <button key={prompt} onClick={() => setAiQuery(prompt)}>{prompt}</button>)}</div>
            <button className="ai-submit" disabled={loading} onClick={recommend}>{loading ? '正在理解需求并查找…' : '让 AI 帮我找 →'}</button>
            <p className="privacy-note">不需要提交姓名；偏好仅用于本次推荐与匿名画像。</p>
          </aside>
          <div className="ai-result">
            <div className="result-top"><div><span>{demoMode ? '可交互演示' : '实时推荐'}</span><h3>{recommendation.campusName || campusName} · 为你筛选</h3></div><b>{recommendation.recommendations?.length || 0}<small>个候选</small></b></div>
            <PreferenceTags preference={recommendation.interpretedPreference}/>
            <div className="recommendation-list">{(recommendation.recommendations || []).slice(0, 3).map((item, index) => {
              const shop = item.shop || {};
              return <article className="recommendation-card" key={shop.id || index} onClick={() => openRecommendation(shop)}><span className="rank">0{index + 1}</span><img src={(shop.images || '').split(',')[0] || './imgs/blogs/4/7/863cc302-d150-420d-a596-b16e9232a1a6.jpg'} alt=""/><div><p>{shop.area || '校园周边'} · {item.distanceKm ? `${item.distanceKm} km` : '距离待定位'}</p><h4>{shop.name || '校园好店'}</h4><small>{item.reason}</small><div className="shop-meta"><span>¥{shop.avgPrice || '--'}/人</span><span>评分 {shop.score ? (shop.score / 10).toFixed(1) : '--'}</span>{(item.matchedTags || []).slice(0, 2).map(tag => <em key={tag}>{tag}</em>)}</div></div><strong>{item.matchScore}<small>% 匹配</small></strong></article>;
            })}</div>
            <div className={`web-discovery ${recommendation.webDiscovery?.available ? 'available' : ''}`}><div><span>⌕</span><b>公开探店网页补充</b><small>{recommendation.webDiscovery?.available ? '已联网检索，点击来源可自行核实' : '未连接联网检索'}</small></div><p>{recommendation.webDiscovery?.summary}</p>{recommendation.webDiscovery?.sources?.length > 0 && <div className="source-links">{recommendation.webDiscovery.sources.map((source, index) => <a key={source.url || index} href={source.url} target="_blank" rel="noreferrer">{source.title || `来源 ${index + 1}`} ↗</a>)}</div>}</div>
            <p className="strategy-line">推荐链路：{recommendation.strategy}</p>
          </div>
        </div>
      </section>

      <section className="category-section"><div className="section-heading"><div><p className="eyebrow">CAMPUS SERVICES</p><h2>今天，需要哪位校园搭子？</h2></div><p>围绕学生高频场景，把找店、活动、运动和生活服务放进一个入口。</p></div><div className="category-grid">{types.map((item,index) => <button className="category-card" key={item.id} onClick={() => location.href=`./shop-list.html?type=${item.id}&name=${encodeURIComponent(item.name)}`}><span className="category-number">0{index+1}</span><img src={item.icon} alt={item.name}/><span className="category-name">{item.name}</span><span className="category-arrow">↗</span></button>)}</div></section>
      <section className="editorial-section" id="inspiration"><div className="section-heading editorial-heading"><div><p className="eyebrow">STUDENT NOTES</p><h2>同学亲测，校园周边真实情报</h2></div><div className="filter-tabs">{['全部',...hotTags].map(tag => <button className={filter===tag?'active':''} key={tag} onClick={() => setFilter(tag)}>{tag}</button>)}</div></div><div className="story-grid">{filteredBlogs.map((blog,index) => <article className={`story-card ${index===0?'featured-story':''}`} key={blog.id} onClick={() => blog.id < 100 && (location.href=`./blog-detail.html?id=${blog.id}`)}><div className="story-image"><img src={blog.img} alt={blog.title}/><span>{blog.tag || '校园发现'}</span></div><div className="story-content"><p className="story-kicker">{blog.area || '校园周边 · 同学亲测'}</p><h3>{blog.title}</h3><p className="story-summary">{blog.summary || '价格、距离、排队时间和适合场景，都由真实体验补充。'}</p><footer><div className="author"><img src={blog.icon || './imgs/icons/default-icon.png'} alt=""/><span><b>{blog.name || '校园体验官'}</b><small>{blog.time || '2 小时前'}</small></span></div><button className={`like-button ${blog.isLike?'liked':''}`} onClick={e => toggleLike(e,blog)}>♡ <span>{Number(blog.liked || 0).toLocaleString()}</span></button></footer></div></article>)}</div><button className="load-more" onClick={() => notify('更多校园情报正在整理中')}>继续逛逛 ↓</button></section>
      <section className="data-invite"><div><p className="eyebrow">CAMPUS IN NUMBERS</p><h2>不只推荐好去处，<br/>也读懂学生的每一次选择。</h2></div><div className="invite-stats"><span><strong>12.8k</strong><small>今日校园行为</small></span><span><strong>86%</strong><small>推荐偏好命中</small></span></div><a href="./analytics.html">打开校园运营看板 <span>↗</span></a></section>
    </main>
    <footer className="site-footer"><Brand footer/><p>源于真实校园需求，由维护者与 OpenAI Codex 协作开发。</p><span>© 2026 HMDP CAMPUS PROJECT</span></footer>{toast && <div className="toast">{toast}</div>}
  </>;
}

createRoot(document.getElementById('root')).render(<HomeApp />);
