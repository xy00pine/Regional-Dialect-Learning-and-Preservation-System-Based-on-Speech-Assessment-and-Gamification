const { request } = require('../../utils/request.js')
const { submitQuizAnswer, BASE_URL } = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    gameType: '',
    apiType: '',

    countdown: 60,
    countdownText: '01:00',
    countdownColor: '#07c160',

    currentQuiz: null,
    selectedOption: '',
    isAnswered: false,
    answerResult: null,

    totalQuestions: 0,
    correctCount: 0,
    score: 0,
    accuracy: 0,

    isGameOver: false,
    loading: false
  },

  onLoad(options) {
    const app = getApp()
    const gameType = options.gameType ? decodeURIComponent(options.gameType) : ''
    const apiType = options.type ? decodeURIComponent(options.type) : ''
    this.setData({
      userId: app.globalData && app.globalData.userId,
      gameType,
      apiType
    })
    this.startGame()
  },

  startGame() {
    this.setData({
      countdown: 60,
      totalQuestions: 0,
      correctCount: 0,
      score: 0,
      accuracy: 0,
      isGameOver: false,
      isAnswered: false,
      selectedOption: '',
      answerResult: null
    })
    this.updateCountdownText()
    this.startTimer()
    this.loadRandomQuiz()
  },

  startTimer() {
    this.timer = setInterval(() => {
      let countdown = this.data.countdown - 1
      if (countdown <= 0) {
        countdown = 0
        this.endGame()
      }
      this.setData({ countdown })
      this.updateCountdownText()
    }, 1000)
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

  loadRandomQuiz() {
    if (this.data.isGameOver) return

    const app = getApp()
    const baseUrl = BASE_URL
    this.setData({ loading: true })

    const data = {}
    if (this.data.apiType) data.type = this.data.apiType

    wx.request({
      method: 'GET',
      url: baseUrl + '/quiz/random',
      data,
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const quiz = res.data.data
          
          if (quiz && quiz.id) {
            console.log('加载题目成功:', quiz)
            
            this.setData({
              currentQuiz: quiz,
              selectedOption: '',
              isAnswered: false,
              answerResult: null,
              _questionStartTime: Date.now()
            })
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

  onSelectOption(e) {
    if (this.data.isAnswered || this.data.isGameOver) return
    const option = e.currentTarget.dataset.option
    console.log('选择选项:', option)
    this.setData({ selectedOption: option })
  },

  onSubmitAnswer() {
    if (this.data.isAnswered || this.data.isGameOver || !this.data.selectedOption) {
      return
    }

    const quiz = this.data.currentQuiz
    const selected = this.data.selectedOption.toUpperCase().trim()
    const startTime = this.data._questionStartTime || Date.now()
    const durationMs = Date.now() - startTime

    this.setData({
      isAnswered: true,
      answerResult: {
        isCorrect: false,
        correctAnswer: '',
        selectedAnswer: selected
      }
    })

    if (this.data.userId && quiz.id) {
      submitQuizAnswer(this.data.userId, quiz.id, selected, durationMs)
        .then(res => {
          if (res && res.code === 200) {
            const data = res.data || {}
            const isCorrect = !!data.correct
            const totalQuestions = this.data.totalQuestions + 1
            const correctCount = isCorrect ? this.data.correctCount + 1 : this.data.correctCount
            const score = this.data.score + (data.score || 0)
            const accuracy = totalQuestions > 0 ? Math.round((correctCount / totalQuestions) * 100) : 0

            this.setData({
              totalQuestions,
              correctCount,
              score,
              accuracy,
              answerResult: {
                isCorrect,
                correctAnswer: data.correctAnswer || '',
                selectedAnswer: selected
              }
            })
          }
          setTimeout(() => {
            if (!this.data.isGameOver) {
              this.loadRandomQuiz()
            }
          }, 500)
        })
        .catch(() => {
          setTimeout(() => {
            if (!this.data.isGameOver) {
              this.loadRandomQuiz()
            }
          }, 500)
        })
      return
    }
    setTimeout(() => {
      if (!this.data.isGameOver) {
        this.loadRandomQuiz()
      }
    }, 500)
  },

  endGame() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
    this.setData({ isGameOver: true })
  },

  onRestart() {
    this.startGame()
  },

  onBack() {
    wx.navigateBack()
  },

  onUnload() {
    if (this.timer) {
      clearInterval(this.timer)
      this.timer = null
    }
  }
})
