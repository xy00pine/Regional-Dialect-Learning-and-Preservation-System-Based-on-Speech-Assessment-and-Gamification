// 答题详情页 - 限时选择题（每日一测等）
const { getRandomQuiz, submitQuizAnswer } = require('../../utils/api.js')

let timerId = null

Page({
  data: {
    userId: null,
    gameType: '',
    apiType: '',
    title: '',
    
    quizId: null,
    questionText: '',
    levelType: '',
    difficulty: 1,
    optionA: '',
    optionB: '',
    optionC: '',
    optionD: '',
    correctOption: '',
    videoUrl: '',
    selectedOption: '',
    countdown: 15,
    startTime: 0,
    submitting: false,
    submitted: false,
    hasResult: false,
    correct: false,
    score: 0,
    coinEarned: 0,
    currentCoin: 0,
    loading: false
  },

  onLoad(options) {
    const app = getApp()
    this.setData({
      userId: app.globalData && app.globalData.userId,
      gameType: options.gameType || '',
      apiType: decodeURIComponent(options.type || ''),
      title: decodeURIComponent(options.title || '每日一测')
    })
    
    wx.setNavigationBarTitle({
      title: this.data.title
    })
    
    this.loadRandomQuiz()
  },

  onUnload() {
    if (timerId) {
      clearInterval(timerId)
      timerId = null
    }
  },

  // 随机拉一道题
  loadRandomQuiz() {
    this.setData({ loading: true })
    
    const type = this.data.apiType || '每日一测'
    
    getRandomQuiz(type)
      .then(res => {
        if (res && res.code === 200) {
          const quiz = res.data
          if (quiz && quiz.id) {
            this.setData({
              quizId: quiz.id,
              questionText: quiz.questionText || '',
              levelType: quiz.levelType || type,
              difficulty: quiz.difficulty || 1,
              optionA: quiz.optionA || '',
              optionB: quiz.optionB || '',
              optionC: quiz.optionC || '',
              optionD: quiz.optionD || '',
              correctOption: quiz.correctOption || '',
              videoUrl: quiz.videoUrl || '',
              loading: false
            })
            this.startCountdown()
          } else {
            wx.showToast({ title: '暂无题目', icon: 'none' })
            this.setData({ loading: false })
          }
        } else {
          wx.showToast({ title: '加载题目失败', icon: 'none' })
          this.setData({ loading: false })
        }
      })
      .catch(() => {
        wx.showToast({ title: '网络错误', icon: 'none' })
        this.setData({ loading: false })
      })
  },

  // 15秒倒计时，到时间有选项就自动提交
  startCountdown() {
    this.setData({
      countdown: 15,
      startTime: Date.now(),
      submitted: false,
      hasResult: false,
      selectedOption: ''
    })
    timerId = setInterval(() => {
      const left = this.data.countdown - 1
      if (left <= 0) {
        clearInterval(timerId)
        timerId = null
        this.setData({ countdown: 0 })
        if (!this.data.submitted && this.data.selectedOption) {
          this.onSubmit()
        }
      } else {
        this.setData({ countdown: left })
      }
    }, 1000)
  },

  onSelectOption(e) {
    if (this.data.submitted) return
    const value = e.currentTarget.dataset.value
    this.setData({ selectedOption: value })
  },

  onSubmit() {
    if (this.data.submitted) return
    if (!this.data.selectedOption) {
      wx.showToast({ title: '请选择一个选项', icon: 'none' })
      return
    }
    
    // 算一下答题耗时
    const durationMs = Date.now() - this.data.startTime
    this.setData({ submitting: true })
    
    submitQuizAnswer(this.data.userId, this.data.quizId, this.data.selectedOption, durationMs)
      .then(res => {
        if (res && res.code === 200) {
          const data = res.data || {}
          this.setData({
            submitted: true,
            hasResult: true,
            correct: !!data.correct,
            score: data.score || 0,
            coinEarned: data.coinEarned || 0,
            currentCoin: data.currentCoin || 0
          })
          
          const app = getApp()
          if (app.globalData) {
            app.globalData.coin = data.currentCoin
          }
          
          // 答完停掉倒计时
          if (timerId) {
            clearInterval(timerId)
            timerId = null
          }
          
          // 短暂展示结果后自动下一题
          setTimeout(() => {
            this.loadRandomQuiz()
          }, 1500)
        } else {
          wx.showToast({ title: res && res.message ? res.message : '提交失败', icon: 'none' })
        }
      })
      .catch(() => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      })
      .finally(() => {
        this.setData({ submitting: false })
      })
  }
})
