import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { getAccessToken, resultData, saveAuthResponse } from './auth-client.js';

function LoginApp() {
  const [phone, setPhone] = useState('');
  const [code, setCode] = useState('');
  const [countdown, setCountdown] = useState(0);
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    if (!countdown) return undefined;
    const timer = window.setInterval(() => setCountdown(value => Math.max(0, value - 1)), 1000);
    return () => window.clearInterval(timer);
  }, [countdown]);

  const validPhone = /^1\d{10}$/.test(phone);

  const sendCode = async () => {
    if (!validPhone) return setMessage('请输入正确的 11 位手机号');
    setMessage('');
    try {
      const response = await fetch(`/api/user/code?phone=${encodeURIComponent(phone)}`, { method: 'POST' });
      await resultData(response);
      setCountdown(60);
      setMessage('验证码已生成；本地开发环境可在后端日志中查看');
    } catch (error) { setMessage(error.message); }
  };

  const login = async event => {
    event.preventDefault();
    if (!validPhone || !code.trim()) return setMessage('请填写手机号和验证码');
    setLoading(true);
    setMessage('');
    try {
      const response = await fetch('/api/user/login', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ phone, code: code.trim() })
      });
      const token = await resultData(response);
      saveAuthResponse(token, response.headers);
      location.replace('./account.html');
    } catch (error) {
      setMessage(error.message || '登录失败，请检查验证码');
    } finally { setLoading(false); }
  };

  return <main className="auth-page">
    <a className="auth-brand" href="./index.html"><span>搭</span><div><b>校园搭子</b><small>CAMPUS MATE</small></div></a>
    <section className="auth-story">
      <p className="eyebrow">ONE ACCOUNT · ALL CAMPUS MOMENTS</p>
      <h1>回来以后，<br/><em>继续发现校园。</em></h1>
      <p>登录后可同步点赞、关注动态、发布探店笔记、查看消息，并让推荐逐步理解你的真实偏好。</p>
      <div className="auth-capabilities"><span><b>01</b>收藏与点赞</span><span><b>02</b>关注 Feed</span><span><b>03</b>发布探店</span><span><b>04</b>消息通知</span></div>
      <blockquote>“身份用于社区互动，AI 找店仍支持匿名体验。”</blockquote>
    </section>
    <section className="auth-card">
      <div className="auth-card-head"><span>手机验证码</span><small>未注册手机号将自动创建账号</small></div>
      {getAccessToken() && <a className="signed-tip" href="./account.html">检测到已有登录，进入个人中心 →</a>}
      <form onSubmit={login}>
        <label>手机号<div className="input-shell"><span>+86</span><input value={phone} onChange={event => setPhone(event.target.value.replace(/\D/g, '').slice(0, 11))} inputMode="numeric" placeholder="请输入手机号" autoComplete="tel"/></div></label>
        <label>验证码<div className="input-shell code-shell"><input value={code} onChange={event => setCode(event.target.value.replace(/\D/g, '').slice(0, 6))} inputMode="numeric" placeholder="6 位验证码" autoComplete="one-time-code"/><button type="button" disabled={countdown > 0} onClick={sendCode}>{countdown ? `${countdown}s` : '获取验证码'}</button></div></label>
        {message && <p className="form-message">{message}</p>}
        <button className="primary-action" disabled={loading} type="submit">{loading ? '正在登录…' : '登录并进入校园 →'}</button>
      </form>
      <p className="auth-agreement">登录即表示同意仅将账号信息用于社区功能和匿名偏好服务。</p>
      <a className="back-home" href="./index.html">← 暂不登录，返回首页</a>
    </section>
  </main>;
}

createRoot(document.getElementById('root')).render(<LoginApp/>);
