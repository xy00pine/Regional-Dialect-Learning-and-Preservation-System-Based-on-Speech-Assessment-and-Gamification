const app = getApp()
const coinManager = require('../../utils/coinManager.js')
const api = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    dialect: 'henan',
    currentQuiz: null,
    loading: false,
    
    countdown: 60,
    countdownText: '01:00',
    countdownColor: '#07c160',
    
    isRecording: false,
    recordingDuration: 0,
    recordingTimer: null,
    hasRecorded: false,
    tempAudioPath: '',
    evaluationResult: null,
    isEvaluating: false,
    
    totalQuestions: 0,
    totalScore: 0,
    bestScores: [],
    maxBestScore: 0,
    
    isGameOver: false
  },

  recorderManager: null,
  countdownTimer: null,

  onLoad(options) {
    const dialect = options.dialect || 'henan'
    this.setData({ dialect })
    
    this.recorderManager = wx.getRecorderManager()
    this.recorderManager.onStart(() => {
      this.setData({ isRecording: true, recordingDuration: 0 })
      this.startRecordingTimer()
    })
    this.recorderManager.onStop((res) => {
      this.stopRecordingTimer()
      this.setData({ 
        isRecording: false, 
        hasRecorded: true,
        tempAudioPath: res.tempFilePath 
      })
    })
    this.recorderManager.onError((err) => {
      this.stopRecordingTimer()
      this.setData({ isRecording: false })
      wx.showToast({ title: '录音失败', icon: 'none' })
    })
    
    if (app.globalData && app.globalData.userId) {
      this.setData({ userId: app.globalData.userId })
      this.startGame()
    } else {
      this.initUser()
    }
  },

  onUnload() {
    this.stopCountdownTimer()
    this.stopRecordingTimer()
  },

  initUser() {
    api.initUser().then(res => {
      if (res && res.code === 200 && res.data) {
        const data = res.data
        app.globalData.userId = data.userId
        coinManager.updateCoin(data.coin || 0)
        this.setData({ userId: data.userId })
        this.startGame()
      }
    }).catch(() => {
      wx.showToast({ title: '登录失败', icon: 'none' })
    })
  },

  startGame() {
    this.setData({
      countdown: 60,
      totalQuestions: 0,
      totalScore: 0,
      bestScores: [],
      isGameOver: false,
      isRecording: false,
      hasRecorded: false,
      evaluationResult: null
    })
    this.updateCountdownText()
    this.startCountdownTimer()
    this.loadRandomQuiz()
  },

  startCountdownTimer() {
    this.countdownTimer = setInterval(() => {
      let countdown = this.data.countdown - 1
      if (countdown <= 0) {
        countdown = 0
        this.endGame()
      }
      this.setData({ countdown })
      this.updateCountdownText()
    }, 1000)
  },

  stopCountdownTimer() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer)
      this.countdownTimer = null
    }
  },

  updateCountdownText() {
    const countdown = this.data.countdown
    const minutes = Math.floor(countdown / 60)
    const seconds = countdown % 60
    const countdownText = `${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`

    let countdownColor = '#07c160'
    if (countdown < 10) {
      countdownColor = '#ff4d4f'
    } else if (countdown < 30) {
      countdownColor = '#faad14'
    }

    this.setData({ countdownText, countdownColor })
  },

  startRecordingTimer() {
    this.setData({ recordingDuration: 0 })
    this.recordingTimer = setInterval(() => {
      this.setData({ 
        recordingDuration: this.data.recordingDuration + 1 
      })
    }, 1000)
  },

  stopRecordingTimer() {
    if (this.recordingTimer) {
      clearInterval(this.recordingTimer)
      this.recordingTimer = null
    }
  },

  loadRandomQuiz() {
    if (this.data.isGameOver) return

    this.setData({ loading: true, hasRecorded: false, evaluationResult: null })

    wx.request({
      method: 'GET',
      url: api.BASE_URL + '/solitaire/random',
      data: {
        userId: this.data.userId,
        dialect: this.data.dialect
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const quiz = res.data.data
          if (quiz && quiz.sentenceId) {
            this.setData({ currentQuiz: quiz })
          } else {
            wx.showToast({ title: '题库为空', icon: 'none' })
            this.endGame()
          }
        } else {
          wx.showToast({ title: '加载题目失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      },
      complete: () => {
        this.setData({ loading: false })
      }
    })
  },

  startRecording() {
    if (this.data.isRecording) return
    
    this.setData({ 
      hasRecorded: false, 
      tempAudioPath: '', 
      evaluationResult: null 
    })
    
    this.recorderManager.start({
      format: 'wav',
      sampleRate: 16000,
      numberOfChannels: 1,
      encodeBitRate: 48000,
      duration: 30000
    })
  },

  stopRecording() {
    if (!this.data.isRecording) return
    this.recorderManager.stop()
  },

  submitEvaluation() {
    if (!this.data.tempAudioPath || this.data.isEvaluating) return
    
    this.setData({ isEvaluating: true })
    
    wx.uploadFile({
      url: api.BASE_URL + '/solitaire/submit',
      filePath: this.data.tempAudioPath,
      name: 'audio',
      formData: {
        userId: this.data.userId,
        sentenceId: this.data.currentQuiz.sentenceId,
        dialect: this.data.currentQuiz.variant || this.data.dialect
      },
      success: (res) => {
        if (res.statusCode === 200) {
          try {
            const data = JSON.parse(res.data)
            if (data.code === 200) {
              const result = data.data
              this.setData({ evaluationResult: result })
              
              if (result.coinEarned > 0) {
                coinManager.updateCoin(result.currentCoin)
              }
              
              this.setData({
                totalQuestions: this.data.totalQuestions + 1,
                totalScore: this.data.totalScore + result.score,
                bestScores: this.data.bestScores.concat([result.bestScore])
              })
              
              setTimeout(() => {
                this.loadRandomQuiz()
              }, 2000)
            } else {
              wx.showToast({ title: '评测失败', icon: 'none' })
            }
          } catch (e) {
            wx.showToast({ title: '评测结果解析失败', icon: 'none' })
          }
        } else {
          wx.showToast({ title: '评测失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '网络错误', icon: 'none' })
      },
      complete: () => {
        this.setData({ isEvaluating: false })
      }
    })
  },

  endGame() {
    this.stopCountdownTimer()
    this.stopRecordingTimer()
    
    const avgScore = this.data.totalQuestions > 0 
      ? Math.round(this.data.totalScore / this.data.totalQuestions) 
      : 0
    const maxBestScore = this.data.bestScores.length > 0 
      ? Math.max(...this.data.bestScores) 
      : 0
    
    this.setData({ 
      isGameOver: true,
      avgScore,
      maxBestScore
    })
  },

  restartGame() {
    this.startGame()
  },

  onBack() {
    wx.navigateBack()
  }
})
