<template>
  <div class="auth-shell">
    <aside class="auth-visual">
      <router-link to="/" class="brand">
        <span class="brand-mark">NH</span>
        <span class="brand-text">
          <strong>NewsHub</strong>
          <small>重庆大学 · 新闻聚合</small>
        </span>
      </router-link>
      <div class="auth-quote">
        <span class="eyebrow" style="color: var(--gold)">Read · Think · Connect</span>
        <h2>把校园里发生的事，<br />整理成可以慢慢读的新闻。</h2>
        <p>
          多线程抓取、结构化解析、图片本地化与编辑化阅读。
          这是《Java 企业级应用》实验五的作品，也是一次把工程做完整的练习。
        </p>
      </div>
      <div class="auth-meta">CHONGQING UNIVERSITY · 2026 AUTUMN</div>
    </aside>

    <main class="auth-form-side">
      <div class="auth-card">
        <span class="eyebrow">Welcome Back</span>
        <h1>登录</h1>
        <p class="sub">登录后可收藏新闻；管理员可进入抓取控制台。</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" autocomplete="username" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码"
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <button type="button" class="auth-submit" :disabled="loading" @click="submit">
            {{ loading ? '登录中…' : '登 录' }}
          </button>
        </el-form>

        <div class="demo-hint">
          演示账号：<br />
          管理员 <code>admin</code> / <code>Admin@123456</code><br />
          普通用户 <code>demo</code> / <code>Demo@123456</code>
        </div>

        <p class="auth-link">
          还没有账号？<router-link to="/register">注册一个</router-link>
          <span style="margin: 0 8px; color: var(--line-strong)">|</span>
          <router-link to="/">先随便逛逛</router-link>
        </p>
      </div>
    </main>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit () {
  if (loading.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    await user.login({ ...form })
    ElMessage.success('登录成功')
    const redirect = route.query.redirect
    router.replace(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : (user.isAdmin ? '/admin' : '/'))
  } catch {
    // http 层已提示
  } finally {
    loading.value = false
  }
}
</script>
