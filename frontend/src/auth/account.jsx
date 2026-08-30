import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { authFetch, clearAuth, getAccessToken, getRefreshToken, resultData } from './auth-client.js';

function AccountApp() {
  const [user, setUser] = useState(null);
  const [info, setInfo] = useState(null);
  const [blogs, setBlogs] = useState([]);
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!getAccessToken() && !getRefreshToken()) {
      location.replace('./login.html');
      return;
    }
    authFetch('/api/user/me').then(resultData).then(async currentUser => {
      if (!currentUser?.id) throw new Error('登录已失效');
      setUser(currentUser);
      const [profileResult, blogResult, unreadResult] = await Promise.allSettled([
        authFetch(`/api/user/info/${currentUser.id}`).then(resultData),
        authFetch('/api/blog/of/me').then(resultData),
        authFetch('/api/notification/unread/count').then(resultData)
      ]);
      if (profileResult.status === 'fulfilled') setInfo(profileResult.value);
      if (blogResult.status === 'fulfilled' && Array.isArray(blogResult.value)) setBlogs(blogResult.value);
      if (unreadResult.status === 'fulfilled') setUnread(Number(unreadResult.value || 0));
    }).catch(() => {
      clearAuth();
      location.replace('./login.html');
    }).finally(() => setLoading(false));
  }, []);

  const logout = async () => {
    try { await authFetch('/api/user/logout', { method: 'POST' }, false); } catch {}
    clearAuth();
    location.replace('./index.html');
  };

  if (loading || !user) return <div className="account-loading"><span>搭</span><p>正在载入你的校园主页…</p></div>;

  return <div className="account-page">
    <header className="account-header"><a className="auth-brand" href="./index.html"><span>搭</span><div><b>校园搭子</b><small>CAMPUS MATE</small></div></a><nav><a href="./index.html">校园发现</a><a href="./index.html#ai-guide">AI 找店</a><a href="./shop-list.html?type=1&name=美食">商户优惠</a></nav><button onClick={logout}>退出登录</button></header>
    <main className="account-main">
      <section className="profile-hero">
        <div className="profile-copy"><p className="eyebrow">MY CAMPUS · MY FOOTPRINT</p><h1>你好，{user.nickName || '校园同学'}。</h1><p>{info?.introduce || '把喜欢的店、遇见的人和每一次校园发现，慢慢留在这里。'}</p><div className="profile-actions"><a href="./info-edit.html">编辑资料</a><a className="filled" href="./blog-edit.html">＋ 发布探店笔记</a></div></div>
        <div className="profile-card"><img src={user.icon || './imgs/icons/default-icon.png'} alt=""/><div><span>校园账号</span><strong>{user.nickName || '校园同学'}</strong><small>ID · {user.id}</small></div><i>已登录</i></div>
      </section>

      <section className="account-grid">
        <article className="account-panel service-panel"><header><div><p className="eyebrow">QUICK ACCESS</p><h2>继续使用原有功能</h2></div><small>认证体系已接回新版首页</small></header><div className="service-grid">
          <a href="./blog-edit.html"><i>✎</i><b>发布笔记</b><span>分享校园探店与生活</span></a>
          <a href="./info.html"><i>◎</i><b>关注动态</b><span>查看关注用户的 Feed</span></a>
          <a href="./notification.html"><i>◌</i><b>消息通知</b><span>{unread ? `${unread} 条未读消息` : '暂无未读消息'}</span></a>
          <a href="./shop-list.html?type=1&name=美食"><i>◇</i><b>商户优惠</b><span>浏览商户、详情与优惠券</span></a>
          <a href="./info-edit.html"><i>⌁</i><b>资料设置</b><span>修改昵称、头像与简介</span></a>
          <a href="./index.html#ai-guide"><i>AI</i><b>智能找店</b><span>按预算与口味推荐</span></a>
        </div></article>

        <aside className="account-panel account-stats"><p className="eyebrow">ACCOUNT PULSE</p><h2>我的校园足迹</h2><div><span><strong>{blogs.length}</strong><small>发布笔记</small></span><span><strong>{unread}</strong><small>未读消息</small></span><span><strong>30</strong><small>偏好保留天数</small></span></div><p>登录状态采用 Access Token + Refresh Token；访问令牌失效后会自动刷新。</p></aside>
      </section>

      <section className="account-panel recent-panel"><header><div><p className="eyebrow">RECENT NOTES</p><h2>最近发布</h2></div><a href="./info.html">查看全部 →</a></header>{blogs.length ? <div className="recent-grid">{blogs.slice(0, 3).map(blog => <a key={blog.id} href={`./blog-detail.html?id=${blog.id}`}><img src={(blog.images || '').split(',')[0] || './imgs/blogs/blog1.jpg'} alt=""/><span><small>{Number(blog.liked || 0).toLocaleString()} 人喜欢</small><b>{blog.title}</b></span></a>)}</div> : <div className="empty-notes"><span>还没有发布过笔记</span><a href="./blog-edit.html">写下第一篇校园发现 →</a></div>}</section>
    </main>
  </div>;
}

createRoot(document.getElementById('root')).render(<AccountApp/>);
