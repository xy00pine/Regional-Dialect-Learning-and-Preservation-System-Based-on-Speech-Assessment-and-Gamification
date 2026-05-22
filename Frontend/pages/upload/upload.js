const api = require('../../utils/api.js')

Page({
  data: {
    userId: null,
    templateId: null,
    title: '',
    scriptText: '',
    audioTempPath: '',
    audioPath: '',
    submitting: false,
    hasResult: false,
    resultMessage: '',
    coinEarned: 0,
    currentCoin: 0
  },

  onLoad(options) {
    const app = getApp()
    this.setData({
      userId: app.globalData && app.globalData.userId,
      templateId: options.templateId,
      title: decodeURIComponent(options.title || ''),
      scriptText: decodeURIComponent(options.scriptText || '')
    })
  },

  onChooseAudio() {
    wx.chooseMessageFile({
      count: 1,
      type: 'file',
      extension: ['mp3', 'wav', 'm4a', 'aac'],
      success: (res) => {
        if (res.tempFiles && res.tempFiles.length > 0) {
          const file = res.tempFiles[0]
          this.setData({
            audioTempPath: file.path,
            audioPath: file.name
          })
        }
      }
    })
  },

  onSubmit() {
    if (!this.data.audioTempPath) {
      wx.showToast({ title: '请先选择音频', icon: 'none' })
      return
    }
    const app = getApp()
    const baseUrl = api.BASE_URL
    this.setData({ submitting: true, hasResult: false })
    wx.uploadFile({
      url: baseUrl + '/work/submit',
      filePath: this.data.audioTempPath,
      name: 'audio',
      formData: {
        userId: String(this.data.userId),
        templateId: String(this.data.templateId)
      },
      success: (res) => {
        try {
          const raw = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
          if (raw.code === 200) {
            const data = raw.data || {}
            this.setData({
              hasResult: true,
              resultMessage: '提交成功',
              coinEarned: data.coinEarned || 0,
              currentCoin: data.currentCoin || 0
            })
            if (app.globalData) {
              app.globalData.coin = data.currentCoin
            }
          } else {
            wx.showToast({ title: raw.message || '提交失败', icon: 'none' })
          }
        } catch (e) {
          wx.showToast({ title: '解析结果失败', icon: 'none' })
        }
      },
      fail: () => {
        wx.showToast({ title: '上传失败', icon: 'none' })
      },
      complete: () => {
        this.setData({ submitting: false })
      }
    })
  }
})

