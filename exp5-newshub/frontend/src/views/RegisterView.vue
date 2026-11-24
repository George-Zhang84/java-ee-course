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
        <span class="eyebrow" style="color: var(--gold)">Join The Reading</span>
        <h2>收藏你关心的，<br />留下自己的阅读线索。</h2>
        <p>
          注册账号即可跨设备保存收藏。账号密码使用 BCrypt 加盐存储，
          接口使用无状态 JWT 认证，注销令牌会进入黑名单。
        </p>
      </div>
      <div class="auth-meta">CHONGQING UNIVERSITY · 2026 AUTUMN</div>
    </aside>

    <main class="auth-form-side">
      <div class="auth-card">
        <span class="eyebrow">Create Account</span>
        <h1>注册</h1>
        <p class="sub">只需几秒钟，就可以开始收藏新闻。</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
          <el-form-item label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="4-20 位字母、数字或下划线" autocomplete="username" />
          </el-form-item>
          <el-form-item label="昵称" prop="nickname">
            <el-input v-model="form.nickname" placeholder="展示在页面右上角（可选）" />
          </el-form-item>
          <el-form-item label="邮箱" prop="email">
            <el-input v-model="form.email" placeholder="用于后续找回密码（可选）" />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" type="password" show-password placeholder="8-32 位，需同时包含字母和数字" autocomplete="new-password" />
          </el-form-item>
          <el-form-item label="确认密码" prop="confirm">
            <el-input v-model="form.confirm" type="password" show-password placeholder="再输入一次密码" autocomplete="new-password" @keyup.enter="submit" />
          </el-form-item>
          <button type="button" class="auth-submit" :disabled="loading" @click="submit">
            {{ loading ? '创建中…' : '创建账号' }}
          </button>
        </el-form>

        <p class="auth-link">
          已经有账号？<router-link to="/login">直接登录</router-link>
        </p>
      </div>
    </main>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const user = useUserStore()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: '', nickname: '', email: '', password: '', confirm: '' })

const validateConfirm = (rule, value, callback) => {
  if (!value) callback(new Error('请再次输入密码'))
  else if (value !== form.password) callback(new Error('两次输入的密码不一致'))
  else callback()
}

const rules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]{4,20}$/, message: '4-20 位字母、数字或下划线', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/, message: '8-32 位且同时包含字母和数字', trigger: 'blur' }
  ],
  confirm: [{ validator: validateConfirm, trigger: 'blur' }]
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
    await user.register({
      username: form.username.trim(),
      nickname: form.nickname.trim() || undefined,
      email: form.email.trim() || undefined,
      password: form.password
    })
    ElMessage.success('注册成功，已自动登录')
    router.replace('/')
  } catch {
    // http 层已提示
  } finally {
    loading.value = false
  }
}
</script>
