const api = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    pageTitle: '',
    gameType: '',
    apiType: '',
    quizList: [],
    loading: false
  },

  onLoad(options) {
    const app = getApp()
    const pageTitle = options.title ? decodeURIComponent(options.title) : '题目列表'
    const gameType = options.gameType ? decodeURIComponent(options.gameType) : ''
    const apiType = options.type ? decodeURIComponent(options.type) : ''
    this.setData({
      userId: app.globalData && app.globalData.userId,
      pageTitle,
      gameType,
      apiType
    })
    this.loadQuiz()
  },

  loadQuiz() {
    const baseUrl = api.BASE_URL
    this.setData({ loading: true })
    const data = {}
    if (this.data.apiType) data.type = this.data.apiType
    wx.request({
      method: 'GET',
      url: baseUrl + '/quiz/list',
      data,
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ quizList: res.data.data || [] })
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

  onTapQuiz(e) {
    const quiz = e.currentTarget.dataset.quiz
    wx.navigateTo({
      url:
        '/pages/quiz/quizDetail?quizId=' +
        quiz.id +
        '&questionText=' +
        encodeURIComponent(quiz.questionText || '') +
        '&levelType=' +
        encodeURIComponent(quiz.levelType || '') +
        '&difficulty=' +
        (quiz.difficulty != null ? quiz.difficulty : '') +
        '&optionA=' +
        encodeURIComponent(quiz.optionA || '') +
        '&optionB=' +
        encodeURIComponent(quiz.optionB || '') +
        '&optionC=' +
        encodeURIComponent(quiz.optionC || '') +
        '&optionD=' +
        encodeURIComponent(quiz.optionD || '') +
        '&videoUrl=' +
        encodeURIComponent(quiz.videoUrl || '')
    })
  }
})
