// 例句学习页 - 核心评测入口
const app = getApp()
const coinManager = require('../../utils/coinManager.js')
const { MATERIAL_URL, BASE_URL, initUser } = require('../../utils/api.js')

// 各方言支持的子变体列表
const DIALECT_VARIANTS = {
  henan: [
    { value: 'henan_luoyang', label: '洛阳话' },
    { value: 'henan_kaifeng', label: '开封话' },
    { value: 'henan_zhengzhou', label: '郑州话' },
    { value: 'henan_shangqiu', label: '商丘话' },
    { value: 'henan_lingbao', label: '灵宝话' }
  ],
  sichuan: [
    { value: 'sichuan_chengdu', label: '成都话' },
    { value: 'sichuan_leshan', label: '乐山话' },
    { value: 'sichuan_yibin', label: '宜宾话' },
    { value: 'sichuan_zigong', label: '自贡话' },
    { value: 'sichuan_yaan', label: '雅安话' }
  ],
  wuyu: [],
  yueyu: []
}

Page({
  data: {
    userId: null,
    dialect: '',
    variant: '',
    variantIndex: 0,
    variantOptions: [],
    showVariantPicker: false,
    sentences: [],
    currentIndex: 0,
    currentSentence: null,
    loading: false,
    progress: {
      total: 0,
      learned: 0,
      percentage: 0
    },
    currentCoin: 0,
    isRecording: false,
    recordingDuration: 0,
    recordingTimer: null,
    hasRecorded: false,
    tempAudioPath: '',
    evaluationResult: null,
    isEvaluating: false,
    evaluationProgress: 0,
    evaluationTimer: null,
    enhancedResult: null,
    enhancementReady: false,
    enhancementPolling: false,
    pollTimer: null,
    baseUrl: '',
    materialUrl: ''
  },

  recorderManager: null,

  onLoad(options) {
    const dialect = options.dialect || 'henan'
    const variantOptions = DIALECT_VARIANTS[dialect] || []
    const showVariantPicker = variantOptions.length > 0
    const defaultVariant = showVariantPicker ? variantOptions[0].value : ''
    const variant = options.variant && showVariantPicker ? options.variant : defaultVariant
    // 从页面参数里取sentenceId，用于从关卡列表跳转时定位到指定例句
    const sentenceId = options.sentenceId ? parseInt(options.sentenceId, 10) : null
    const validSentenceId = (sentenceId && !isNaN(sentenceId)) ? sentenceId : null
    
    const variantIndex = variantOptions.findIndex(v => v.value === variant)
    const baseUrl = BASE_URL
    const materialUrl = MATERIAL_URL
    
    this.setData({ 
      dialect, 
      variant, 
      variantOptions,
      showVariantPicker,
      variantIndex: variantIndex >= 0 ? variantIndex : 0,
      sentenceId: validSentenceId,
      baseUrl,
      materialUrl
    })
    
    // 初始化录音管理器，绑定开始/停止/出错回调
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
      this.loadCoin()
      this.loadSentences()
    } else {
      this.initUser()
    }
  },

  // 切换方言子变体时重新加载例句
  onVariantChange(e) {
    this.stopPolling()
    const index = parseInt(e.detail.value)
    const variant = this.data.variantOptions[index].value
    this.setData({ 
      variant, 
      variantIndex: index,
      hasRecorded: false,
      tempAudioPath: '',
      evaluationResult: null,
      enhancedResult: null,
      enhancementReady: false,
      enhancementPolling: false,
      _learnMarked: false
    })
    this.loadSentences()
  },

  onShow() {
    this.loadCoin()
  },

  onUnload() {
    this.stopRecordingTimer()
    this.stopEvaluationTimer()
    this.stopPolling()
  },

  // 录音计时器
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

  // 评测进度条模拟（实际评测时间不确定，用渐进式进度给用户反馈）
  startEvaluationTimer() {
    this.setData({ evaluationProgress: 0 })
    this.evaluationTimer = setInterval(() => {
      // 最多到95%，等真正结果回来再跳到100%
      const newProgress = Math.min(this.data.evaluationProgress + 7, 95)
      this.setData({ evaluationProgress: newProgress })
    }, 1000)
  },

  stopEvaluationTimer() {
    if (this.evaluationTimer) {
      clearInterval(this.evaluationTimer)
      this.evaluationTimer = null
    }
  },

  startRecording() {
    if (this.data.isRecording) return

    // 录音前先暂停视频播放，避免音源冲突
    try {
      const videoContext = wx.createVideoContext('standardVideo', this)
      if (videoContext) videoContext.pause()
    } catch (e) {}

    this.setData({ 
      hasRecorded: false, 
      tempAudioPath: '', 
      evaluationResult: null 
    })
    
    // wav格式 + 16k采样率，和后端MFCC特征提取对齐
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

  // 提交录音到后端进行评测（先快速返回基础结果，后台异步增强）
  submitEvaluation() {
    if (!this.data.tempAudioPath || this.data.isEvaluating) return
    
    this.setData({ 
      isEvaluating: true,
      evaluationProgress: 0,
      enhancementReady: false,
      enhancementPolling: false,
      enhancedResult: null
    })
    this.stopPolling()
    this.startEvaluationTimer()
    
    wx.uploadFile({
      url: this.data.baseUrl + '/pronunciation/evaluate-sentence',
      filePath: this.data.tempAudioPath,
      name: 'audio',
      formData: {
        userId: this.data.userId,
        sentenceId: this.data.currentSentence.id,
        dialect: this.data.dialect,
        variant: this.data.variant
      },
      success: (res) => {
        this.stopEvaluationTimer()
        this.setData({ evaluationProgress: 100 })
        
        setTimeout(() => {
          if (res.statusCode === 200) {
            let data
            try {
              data = JSON.parse(res.data)
            } catch (e) {
              this.setData({ isEvaluating: false })
              wx.showToast({ title: '评测结果解析失败', icon: 'none' })
              return
            }
            if (data.code === 200) {
              const result = data.data
              this.setData({ evaluationResult: result })
              
              if (result.coinEarned > 0) {
                coinManager.updateCoin(result.currentCoin)
                this.setData({ currentCoin: result.currentCoin })
              }
              
              if (result.passed) {
                const idx = this.data.currentIndex
                const key = 'sentences[' + idx + '].learned'
                this.setData({ [key]: 1 })
                if (!this.data._learnMarked) {
                  this.setData({ _learnMarked: true })
                  this.markAsLearned()
                }
              } else {
                const idx = this.data.currentIndex
                const scoreKey = 'sentences[' + idx + '].evaluationScore'
                if (result.score > (this.data.sentences[idx].evaluationScore || 0)) {
                  this.setData({ [scoreKey]: result.score })
                }
              }

              if (result.enhancementPending && result.evalId) {
                this.startPollingEnhancedResult(result.evalId)
              } else {
                this.setData({ isEvaluating: false })
              }
            } else {
              this.setData({ isEvaluating: false })
              wx.showToast({ title: '评测失败', icon: 'none' })
            }
          } else {
            this.setData({ isEvaluating: false })
            wx.showToast({ title: '评测失败', icon: 'none' })
          }
        }, 300)
      },
      fail: () => {
        this.stopEvaluationTimer()
        this.setData({ isEvaluating: false })
        wx.showToast({ title: '网络错误', icon: 'none' })
      },
      complete: () => {
        setTimeout(() => {
          this.setData({ isEvaluating: false })
        }, 500)
      }
    })
  },

  // 轮询异步增强结果（讯飞+豆包）
  startPollingEnhancedResult(evalId) {
    const poll = () => {
      wx.request({
        method: 'GET',
        url: this.data.baseUrl + '/pronunciation/enhanced-result',
        data: { evalId: evalId },
        success: (res) => {
          if (res.statusCode === 200 && res.data) {
            if (res.data.code === 200 && res.data.data) {
              this.stopPolling()
              this.setData({ enhancementReady: true, enhancementPolling: false })
              this.setData({ enhancedResult: res.data.data })
            }
          }
        }
      })
    }

    this.setData({ enhancementReady: false, enhancementPolling: true })
    this.pollTimer = setInterval(poll, 1500)
    poll()
  },

  stopPolling() {
    if (this.pollTimer) {
      clearInterval(this.pollTimer)
      this.pollTimer = null
    }
  },

  showEnhancedResult() {
    if (this.data.enhancedResult) {
      this.setData({ 
        evaluationResult: this.data.enhancedResult,
        enhancementReady: false
      })
    }
  },

  resetRecording() {
    this.stopPolling()
    this.setData({ 
      hasRecorded: false, 
      tempAudioPath: '', 
      evaluationResult: null,
      enhancedResult: null,
      enhancementReady: false,
      enhancementPolling: false,
      _learnMarked: false
    })
  },

  loadCoin() {
    coinManager.getCoin().then(coin => {
      this.setData({ currentCoin: coin })
    })
  },

  initUser() {
    initUser().then(res => {
      if (res && res.code === 200 && res.data) {
        const data = res.data
        app.globalData.userId = data.userId
        coinManager.updateCoin(data.coin || 0)
        this.setData({ 
          userId: data.userId,
          currentCoin: data.coin || 0
        })
        this.loadSentences()
      }
    }).catch(() => {
      wx.showToast({ title: '登录失败', icon: 'none' })
    })
  },

  // 加载例句列表，处理视频URL拼接和当前例句定位
  loadSentences() {
    this.setData({ loading: true })
    
    wx.request({
      method: 'GET',
      url: this.data.baseUrl + '/sentence/list',
      data: {
        userId: this.data.userId,
        dialect: this.data.dialect,
        variant: this.data.variant
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const sentences = res.data.data || []
          // 相对路径的videoUrl要拼上素材服务器地址
          sentences.forEach(s => {
            if (s.videoUrl && !s.videoUrl.startsWith('http')) {
              s.videoUrl = MATERIAL_URL + s.videoUrl
            }
          })
          this.setData({ sentences })
          
          // 定位当前例句：优先用sentenceId，其次保持之前的，最后默认第一个
          if (this.data.sentenceId && this.data.sentences.length > 0 && !this.data.currentSentence) {
            const index = sentences.findIndex(s => s.id === this.data.sentenceId)
            if (index !== -1) {
              this.setData({ 
                currentIndex: index,
                currentSentence: sentences[index]
              })
            } else {
              this.setData({ 
                currentIndex: 0,
                currentSentence: sentences[0]
              })
            }
          } else if (sentences.length > 0 && !this.data.currentSentence) {
            this.setData({ 
              currentIndex: 0,
              currentSentence: sentences[0]
            })
          } else if (this.data.currentSentence && sentences.length > 0) {
            // 切换变体后重新加载，尝试保持当前例句
            const currentId = this.data.currentSentence.id
            const index = sentences.findIndex(s => s.id === currentId)
            if (index !== -1) {
              this.setData({ 
                currentIndex: index,
                currentSentence: sentences[index]
              })
            } else {
              this.setData({ 
                currentIndex: 0,
                currentSentence: sentences[0]
              })
            }
          } else if (sentences.length > 0) {
            this.setData({ 
              currentIndex: 0,
              currentSentence: sentences[0]
            })
          }
          
          this.loadProgress()
        }
      },
      complete: () => {
        this.setData({ loading: false })
      },
      fail: () => {
        wx.showToast({ title: '例句加载失败', icon: 'none' })
      }
    })
  },

  loadProgress() {
    wx.request({
      method: 'GET',
      url: this.data.baseUrl + '/sentence/progress',
      data: {
        userId: this.data.userId,
        dialect: this.data.dialect
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          this.setData({ progress: res.data.data })
        }
      },
      fail: () => {
        console.warn('进度加载失败')
      }
    })
  },

  prevSentence() {
    if (this.data.currentIndex > 0) {
      this.stopPolling()
      const newIndex = this.data.currentIndex - 1
      this.setData({ 
        currentIndex: newIndex,
        currentSentence: this.data.sentences[newIndex],
        hasRecorded: false,
        tempAudioPath: '',
        evaluationResult: null,
        enhancedResult: null,
        enhancementReady: false,
        enhancementPolling: false,
        _learnMarked: false
      })
    }
  },

  nextSentence() {
    if (this.data.currentIndex < this.data.sentences.length - 1) {
      this.stopPolling()
      const newIndex = this.data.currentIndex + 1
      this.setData({ 
        currentIndex: newIndex,
        currentSentence: this.data.sentences[newIndex],
        hasRecorded: false,
        tempAudioPath: '',
        evaluationResult: null,
        enhancedResult: null,
        enhancementReady: false,
        enhancementPolling: false,
        _learnMarked: false
      })
    }
  },

  // 标记例句为已学习（需要评测通过才能标记）
  markAsLearned() {
    if (!this.data.evaluationResult || !this.data.evaluationResult.passed) {
      wx.showToast({ 
        title: '请先完成语音评测并达到60分以上', 
        icon: 'none',
        duration: 2000
      })
      return
    }
    
    wx.request({
      method: 'POST',
      url: this.data.baseUrl + '/sentence/learn',
      header: { 'content-type': 'application/json' },
      data: {
        userId: this.data.userId,
        sentenceId: this.data.currentSentence.id,
        dialect: this.data.dialect,
        variant: this.data.variant
      },
      success: (res) => {
        if (res.statusCode === 200 && res.data && res.data.code === 200) {
          const result = res.data.data
          if (result.success) {
            wx.showToast({ title: '已标记为已学习', icon: 'success' })
          } else {
            wx.showToast({ title: result.message || '标记失败', icon: 'none' })
          }
        }
      },
      fail: () => {
        wx.showToast({ title: '标记失败', icon: 'none' })
      }
    })
  },

  onBack() {
    wx.navigateBack()
  }
})
