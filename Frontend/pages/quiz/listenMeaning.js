const { getListenMeaningQuiz, submitListenMeaningAnswer, MATERIAL_URL } = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    dialect: '',
    videoUrl: '',
    sentenceTitle: '',
    optionA: '',
    optionB: '',
    optionC: '',
    optionD: '',
    selectedOption: '',
    selectedText: '',
    countdown: 15,
    startTime: 0,
    loading: false,
    submitting: false,
    submitted: false,
    hasResult: false,
    correct: false,
    score: 0,
    coinEarned: 0,
    currentCoin: 0
  },

  onLoad(options) {
    const app = getApp()
    this.setData({
      userId: app.globalData && app.globalData.userId,
      dialect: options.dialect ? decodeURIComponent(options.dialect) : ''
    })
    this.loadQuiz()
  },

  onUnload() {
    if (this.timerId) {
      clearInterval(this.timerId)
      this.timerId = null
    }
  },

  loadQuiz() {
    this.setData({ loading: true })
    getListenMeaningQuiz(this.data.dialect)
      .then(res => {
        if (res && res.code === 200) {
          const data = res.data || {}
          if (data.videoUrl) {
            let videoUrl = data.videoUrl
            if (videoUrl && !videoUrl.startsWith('http')) {
              videoUrl = MATERIAL_URL + videoUrl
            }
            this.setData({
              videoUrl: videoUrl,
              sentenceTitle: data.sentenceTitle,
              optionA: data.optionA || '',
              optionB: data.optionB || '',
              optionC: data.optionC || '',
              optionD: data.optionD || '',
              quizId: data.id,
              loading: false
            })
            this.startCountdown()
          } else {
            this.setData({ loading: false })
            wx.showToast({ title: '暂无题目', icon: 'none' })
          }
        } else {
          this.setData({ loading: false })
          wx.showToast({ title: '加载题目失败', icon: 'none' })
        }
      })
      .catch(() => {
        this.setData({ loading: false })
        wx.showToast({ title: '网络错误', icon: 'none' })
      })
  },

  startCountdown() {
    this.setData({
      countdown: 15,
      startTime: Date.now(),
      submitted: false,
      hasResult: false,
      selectedOption: '',
      selectedText: ''
    })
    this.timerId = setInterval(() => {
      const left = this.data.countdown - 1
      if (left <= 0) {
        clearInterval(this.timerId)
        this.timerId = null
        this.setData({ countdown: 0 })
        if (this.data.selectedOption && !this.data.submitted) {
          this.onSubmit()
        }
      } else {
        this.setData({ countdown: left })
      }
    }, 1000)
  },

  onSelectOption(e) {
    const value = e.currentTarget.dataset.value
    const text = e.currentTarget.dataset.text
    this.setData({ selectedOption: value, selectedText: text })
  },

  onSubmit() {
    if (this.data.submitted) return
    if (!this.data.selectedOption) {
      wx.showToast({ title: '请选择一个选项', icon: 'none' })
      return
    }
    const durationMs = Date.now() - this.data.startTime
    this.setData({ submitting: true })
    
    submitListenMeaningAnswer(
      this.data.userId,
      this.data.quizId,
      this.data.selectedText,
      durationMs
    )
      .then(res => {
        if (res && res.code === 200) {
          const data = res.data || {}
          this.setData({
            submitted: true,
            hasResult: true,
            correct: !!data.correct,
            score: data.score || 0,
            coinEarned: data.coinEarned || 0,
            currentCoin: data.currentCoin || 0,
            correctAnswer: data.correctAnswer || ''
          })
          const app = getApp()
          if (app.globalData) {
            app.globalData.coin = data.currentCoin
          }
          if (this.timerId) {
            clearInterval(this.timerId)
            this.timerId = null
          }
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
  },

  onNext() {
    this.loadQuiz()
  },

  onVideoError(e) {
    console.error('视频播放错误:', e.detail)
    wx.showToast({ title: '视频加载失败', icon: 'none' })
  }
})
