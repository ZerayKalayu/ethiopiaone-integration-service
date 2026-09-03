<div class="login-wrapper">

  <!-- ── Left panel ─────────────────────────────────────── -->
  <aside class="left-panel">
    <div class="left-inner">

      <div class="brand">
        <div class="brand-icon">
          <span class="material-icons">account_balance</span>
        </div>
        <div>
          <h1 class="brand-name">Citizen Portal</h1>
          <p class="brand-tagline">Government Services Made Simple</p>
        </div>
      </div>

      <div class="hero-content">
        <h2 class="hero-title">
          Access Government<br>
          Services Anytime,<br>
          Anywhere.
        </h2>

        <p class="hero-sub">
          Your one-stop platform for all citizen services — certificates, payments, documents and more.
        </p>

        <ul class="features-list">
          <li class="feature-item">✔ Secure Authentication</li>
          <li class="feature-item">✔ Fast Service Access</li>
          <li class="feature-item">✔ Digital Certificates</li>
        </ul>
      </div>

      <div class="stats-row">
        <div class="stat"><span class="stat-num">2.4M+</span><span class="stat-lbl">Citizens</span></div>
        <div class="stat"><span class="stat-num">150+</span><span class="stat-lbl">Services</span></div>
        <div class="stat"><span class="stat-num">99.9%</span><span class="stat-lbl">Uptime</span></div>
      </div>

    </div>
  </aside>

  <!-- ── Right panel ─────────────────────────────────────── -->
  <main class="right-panel">

    <div class="form-card">

      <div class="form-header">
        <span class="material-icons emblem">account_circle</span>
        <h2>Welcome Back</h2>
        <p>Sign in to your Citizen Portal account</p>
      </div>

      <form id="kc-form-login" action="${url.loginAction}" method="post">

        <div class="field-group">
          <label>Email Address</label>
          <input name="username" type="text" placeholder="you@example.gov.in" />
        </div>

        <div class="field-group">
          <label>Password</label>
          <input name="password" type="password" placeholder="Enter password" />
        </div>

        <button type="submit" class="submit-btn">
          Continue with Government SSO
        </button>

      </form>

      <div class="footer-note">
        © Citizen Portal · <a href="#">Privacy</a> · <a href="#">Terms</a>
      </div>

    </div>

  </main>

</div>

<style>
  body {
    margin: 0;
    font-family: Arial, sans-serif;
  }

  /* Layout */
  .login-wrapper {
    display: flex;
    height: 100vh;
  }

  /* LEFT PANEL */
  .left-panel {
    flex: 1.2;
    background: linear-gradient(135deg, #0f2c59, #1e4d8f);
    color: white;
    padding: 60px;
  }

  .left-inner {
    max-width: 500px;
  }

  .brand {
    display: flex;
    align-items: center;
    gap: 15px;
    margin-bottom: 50px;
  }

  .brand-icon {
    font-size: 40px;
  }

  .brand-name {
    font-size: 28px;
    margin: 0;
  }

  .brand-tagline {
    opacity: 0.8;
  }

  .hero-title {
    font-size: 36px;
    margin-bottom: 20px;
  }

  .hero-sub {
    opacity: 0.85;
    margin-bottom: 30px;
  }

  .features-list {
    list-style: none;
    padding: 0;
  }

  .feature-item {
    margin: 10px 0;
  }

  /* RIGHT PANEL */
  .right-panel {
    flex: 1;
    display: flex;
    justify-content: center;
    align-items: center;
    background: #f5f7fb;
  }

  .form-card {
    width: 380px;
    background: white;
    padding: 40px;
    border-radius: 12px;
    box-shadow: 0 10px 30px rgba(0,0,0,0.1);
  }

  .form-header {
    text-align: center;
    margin-bottom: 30px;
  }

  .emblem {
    font-size: 40px;
    color: #1e4d8f;
  }

  .field-group {
    margin-bottom: 20px;
  }

  .field-group label {
    display: block;
    margin-bottom: 8px;
    font-weight: 500;
    color: #333;
  }

  .field-group input {
    width: 100%;
    padding: 12px;
    border: 1px solid #ddd;
    border-radius: 6px;
    font-size: 14px;
    box-sizing: border-box;
  }

  .field-group input:focus {
    outline: none;
    border-color: #1e4d8f;
  }

  .submit-btn {
    width: 100%;
    padding: 12px;
    background: #1e4d8f;
    color: white;
    border: none;
    border-radius: 6px;
    cursor: pointer;
    font-size: 16px;
    font-weight: 500;
    margin-top: 10px;
  }

  .submit-btn:hover {
    background: #163a6b;
  }

  .stats-row {
    display: flex;
    justify-content: space-between;
    margin-top: 50px;
    padding-top: 30px;
    border-top: 1px solid rgba(255,255,255,0.2);
  }

  .stat {
    text-align: center;
  }

  .stat-num {
    display: block;
    font-size: 24px;
    font-weight: bold;
  }

  .stat-lbl {
    font-size: 12px;
    opacity: 0.8;
  }

  .footer-note {
    text-align: center;
    margin-top: 30px;
    font-size: 12px;
    color: #888;
  }

  .footer-note a {
    color: #1e4d8f;
    text-decoration: none;
  }

  .footer-note a:hover {
    text-decoration: underline;
  }
</style>