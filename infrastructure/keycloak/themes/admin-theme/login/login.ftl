<#import "template.ftl" as layout>

<@layout.registrationLayout displayMessage=false; section>
  
  <#if section == "form">

  <div class="admin-login-wrapper">

    <div class="admin-card">

      <div class="admin-header">
        <span class="material-icons">admin_panel_settings</span>
        <h2>Admin Access</h2>
        <p>Secure Government Internal System</p>
      </div>

      <form id="kc-form-login" action="${url.loginAction}" method="post">

        <div class="field">
          <label>Username</label>
          <input name="username" type="text" />
        </div>

        <div class="field">
          <label>Password</label>
          <input name="password" type="password" />
        </div>

        <button type="submit" class="admin-btn">
          Sign In Securely
        </button>

      </form>

      <div class="security-note">
        🔒 Restricted Access – Authorized Personnel Only
      </div>

    </div>

  </div>

  </#if>

</@layout.registrationLayout>