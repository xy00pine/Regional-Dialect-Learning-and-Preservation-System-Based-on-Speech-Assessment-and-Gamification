const cityBoundaries = require('../../data/cityBoundaries.js')
const QQMapWX = require('../../libs/qqmap-wx-jssdk.min.js')
const { tencentMapKey } = require('../../config/env.js')

const VARIANTS_WITH_DATA = {
  henan: ['henan_zhengzhou', 'henan_kaifeng', 'henan_luoyang', 'henan_lingbao', 'henan_shangqiu'],
  sichuan: ['sichuan_chengdu', 'sichuan_leshan', 'sichuan_yibin', 'sichuan_zigong', 'sichuan_yaan'],
  wuyu: ['wuyu_shanghai'],
  yueyu: ['yueyu_guangzhou']
}

const CITY_CENTERS = {
  henan_zhengzhou: {latitude: 34.75, longitude: 113.65},
  henan_kaifeng: {latitude: 34.80, longitude: 114.35},
  henan_luoyang: {latitude: 34.68, longitude: 112.45},
  henan_lingbao: {latitude: 34.52, longitude: 110.88},
  henan_shangqiu: {latitude: 34.41, longitude: 115.65},
  henan_pingdingshan: {latitude: 33.77, longitude: 113.19},
  henan_anyang: {latitude: 36.10, longitude: 114.39},
  henan_hebi: {latitude: 35.75, longitude: 114.30},
  henan_xinxiang: {latitude: 35.30, longitude: 113.88},
  henan_jiaozuo: {latitude: 35.24, longitude: 113.25},
  henan_puyang: {latitude: 35.76, longitude: 115.03},
  henan_xuchang: {latitude: 34.03, longitude: 113.85},
  henan_luohe: {latitude: 33.58, longitude: 114.02},
  henan_nanyang: {latitude: 33.00, longitude: 112.53},
  henan_xinyang: {latitude: 32.13, longitude: 114.07},
  henan_zhoukou: {latitude: 33.63, longitude: 114.65},
  henan_zhumadian: {latitude: 32.98, longitude: 114.02},
  henan_jiyuan: {latitude: 35.07, longitude: 112.60},
  sichuan_chengdu: {latitude: 30.57, longitude: 104.07},
  sichuan_mianyang: {latitude: 31.47, longitude: 104.73},
  sichuan_deyang: {latitude: 31.13, longitude: 104.40},
  sichuan_nanchong: {latitude: 30.80, longitude: 106.11},
  sichuan_guangyuan: {latitude: 32.44, longitude: 105.84},
  sichuan_suining: {latitude: 30.53, longitude: 105.59},
  sichuan_neijiang: {latitude: 29.58, longitude: 105.06},
  sichuan_leshan: {latitude: 29.55, longitude: 103.77},
  sichuan_zigong: {latitude: 29.34, longitude: 104.78},
  sichuan_luzhou: {latitude: 28.87, longitude: 105.44},
  sichuan_yibin: {latitude: 28.77, longitude: 104.62},
  sichuan_dazhou: {latitude: 31.21, longitude: 107.47},
  sichuan_guangan: {latitude: 30.47, longitude: 106.63},
  sichuan_meishan: {latitude: 30.08, longitude: 103.85},
  sichuan_ziyang: {latitude: 30.13, longitude: 104.63},
  sichuan_yaan: {latitude: 30.01, longitude: 103.00},
  sichuan_bazhong: {latitude: 31.87, longitude: 106.77},
  sichuan_panzhihua: {latitude: 26.58, longitude: 101.72},
  sichuan_liangshan: {latitude: 27.88, longitude: 102.27},
  sichuan_aba: {latitude: 31.90, longitude: 102.22},
  sichuan_ganzi: {latitude: 30.05, longitude: 101.96},
  yueyu_guangzhou: {latitude: 23.13, longitude: 113.27},
  guangdong_shenzhen: {latitude: 22.55, longitude: 114.07},
  guangdong_zhuhai: {latitude: 22.27, longitude: 113.58},
  guangdong_foshan: {latitude: 23.02, longitude: 113.12},
  guangdong_dongguan: {latitude: 23.02, longitude: 113.75},
  guangdong_zhongshan: {latitude: 22.52, longitude: 113.38},
  guangdong_jiangmen: {latitude: 22.58, longitude: 113.08},
  guangdong_zhaoqing: {latitude: 23.05, longitude: 112.47},
  guangdong_huizhou: {latitude: 23.11, longitude: 114.42},
  guangdong_shantou: {latitude: 23.35, longitude: 116.68},
  guangdong_chaozhou: {latitude: 23.66, longitude: 116.63},
  guangdong_jieyang: {latitude: 23.55, longitude: 116.37},
  guangdong_shanwei: {latitude: 22.79, longitude: 115.37},
  guangdong_zhanjiang: {latitude: 21.27, longitude: 110.36},
  guangdong_maoming: {latitude: 21.66, longitude: 110.93},
  guangdong_yangjiang: {latitude: 21.86, longitude: 111.98},
  guangdong_shaoguan: {latitude: 24.81, longitude: 113.60},
  guangdong_qingyuan: {latitude: 23.68, longitude: 113.06},
  guangdong_meizhou: {latitude: 24.29, longitude: 116.12},
  guangdong_heyuan: {latitude: 23.74, longitude: 114.70},
  guangdong_yunfu: {latitude: 22.93, longitude: 112.04},
  wuyu_shanghai: {latitude: 31.23, longitude: 121.47},
  jiangsu_nanjing: {latitude: 32.06, longitude: 118.80},
  jiangsu_suzhou: {latitude: 31.30, longitude: 120.62},
  jiangsu_wuxi: {latitude: 31.49, longitude: 120.31},
  jiangsu_changzhou: {latitude: 31.77, longitude: 119.97},
  jiangsu_nantong: {latitude: 31.98, longitude: 120.86},
  jiangsu_yangzhou: {latitude: 32.40, longitude: 119.42},
  jiangsu_zhenjiang: {latitude: 32.19, longitude: 119.45},
  jiangsu_taizhou: {latitude: 32.46, longitude: 119.92},
  jiangsu_yancheng: {latitude: 33.35, longitude: 120.16},
  jiangsu_huaian: {latitude: 33.55, longitude: 119.01},
  jiangsu_suqian: {latitude: 33.96, longitude: 118.28},
  jiangsu_lianyungang: {latitude: 34.60, longitude: 119.22},
  jiangsu_xuzhou: {latitude: 34.26, longitude: 117.18}
}

Component({
  properties: {
    dialect: {
      type: String,
      value: 'henan'
    },
    regionProgress: {
      type: Array,
      value: []
    },
    height: {
      type: Number,
      value: 400
    }
  },

  data: {
    latitude: 34.5,
    longitude: 113.5,
    scale: 6,
    circles: [],
    markers: [],
    loading: true,
    mapTitle: '河南方言地图',
    mapSetting: {
      skew: 0,
      rotate: 0,
      showCompass: false,
      showScale: false,
      enableZoom: true,
      subkey: tencentMapKey
    },
    selectedRegion: null,
    showCallout: false,
    calloutData: {
      regionName: '',
      variantName: '',
      dialectArea: '',
      progress: 0,
      learned: false,
      hasData: false
    }
  },

  lifetimes: {
    attached() {
      this.mapContext = null
      this.qqmap = new QQMapWX({ key: tencentMapKey })
    },
    ready() {
      this.initMap()
    }
  },

  observers: {
    'dialect': function(dialect) {
      this.updateMap(dialect, this.data.regionProgress)
    },
    'regionProgress': function(progress) {
      this.updateMap(this.data.dialect, progress)
    }
  },

  methods: {
    initMap() {
      this.setData({ loading: true })
      this.mapContext = wx.createMapContext('dialectMap', this)
      setTimeout(() => {
        this.updateMap(this.data.dialect, this.data.regionProgress)
        this.setData({ loading: false })
      }, 300)
    },

    updateMap(dialect, progress) {
      const dialectKey = this.getDialectKey(dialect)
      const boundaryData = cityBoundaries[dialectKey]

      if (!boundaryData) {
        console.error('未找到方言数据:', dialect)
        return
      }

      const centerMap = {
        'henan': { latitude: 34.0, longitude: 113.5, scale: 7, name: '河南' },
        'sichuan': { latitude: 30.5, longitude: 103.5, scale: 6, name: '四川' },
        'guangdong': { latitude: 23.2, longitude: 113.5, scale: 7, name: '广东' },
        'jiangsu': { latitude: 32.0, longitude: 120.0, scale: 6, name: '江苏' }
      }

      const center = centerMap[dialectKey] || centerMap['henan']
      const variantsWithData = VARIANTS_WITH_DATA[dialect] || []

      const learnedVariants = new Set()
      const progressMap = {}

      if (progress && progress.length > 0) {
        progress.forEach(p => {
          if (p && p.variant) {
            progressMap[p.variant] = p
            if (p.learned === true) {
              learnedVariants.add(p.variant)
            }
          }
        })
      }

      this._progressMap = progressMap
      this._learnedVariants = learnedVariants

      const circles = []
      const markers = []

      const cityCenters = []
      boundaryData.cities.forEach(city => {
        const cityCenter = CITY_CENTERS[city.variant]
        const centerLat = cityCenter ? cityCenter.latitude : city.points.reduce((sum, p) => sum + p.latitude, 0) / city.points.length
        const centerLng = cityCenter ? cityCenter.longitude : city.points.reduce((sum, p) => sum + p.longitude, 0) / city.points.length
        cityCenters.push({ variant: city.variant, lat: centerLat, lng: centerLng })
      })

      boundaryData.cities.forEach((city, index) => {
        const cityVariant = city.variant
        const hasData = variantsWithData.includes(cityVariant)
        const isLearned = learnedVariants.has(cityVariant)

        const cityCenter = CITY_CENTERS[cityVariant]
        const centerLat = cityCenter ? cityCenter.latitude : city.points.reduce((sum, p) => sum + p.latitude, 0) / city.points.length
        const centerLng = cityCenter ? cityCenter.longitude : city.points.reduce((sum, p) => sum + p.longitude, 0) / city.points.length

        if (hasData) {
          let fillColor = '#21262dAA'
          let strokeColor = '#30363dCC'
          let strokeWidth = 2

          if (isLearned) {
            fillColor = '#FF6B0088'
            strokeColor = '#FF8C33FF'
            strokeWidth = 3
          }

          let maxDistKm = 0
          city.points.forEach(p => {
            const d = this.haversine(centerLat, centerLng, p.latitude, p.longitude)
            if (d > maxDistKm) maxDistKm = d
          })
          let radius = Math.max(maxDistKm * 1000 * 1.1, 30000)

          let minNeighborDistKm = Infinity
          cityCenters.forEach(other => {
            if (other.variant === cityVariant) return
            const d = this.haversine(centerLat, centerLng, other.lat, other.lng)
            if (d < minNeighborDistKm) minNeighborDistKm = d
          })
          const maxAllowedRadius = minNeighborDistKm * 1000 * 0.45
          radius = Math.min(radius, maxAllowedRadius)
          radius = Math.max(radius, 20000)

          circles.push({
            latitude: centerLat,
            longitude: centerLng,
            radius: radius,
            color: strokeColor,
            fillColor: fillColor,
            strokeWidth: strokeWidth
          })
        }

        if (!hasData) {
          const cityNameShort = city.name.replace(/市|州|地区|县/g, '')

          markers.push({
            id: index,
            latitude: centerLat,
            longitude: centerLng,
            width: 0,
            height: 0,
            label: {
              content: cityNameShort,
              color: '#484f58',
              fontSize: 10,
              bgColor: 'rgba(22, 27, 34, 0.6)',
              padding: 4,
              borderRadius: 6,
              textAlign: 'center',
              anchorX: 0,
              anchorY: -10
            }
          })
        }
      })

      this.setData({
        latitude: center.latitude,
        longitude: center.longitude,
        scale: center.scale,
        mapTitle: center.name + '方言地图',
        circles: circles,
        markers: markers
      })
    },

    haversine(lat1, lng1, lat2, lng2) {
      const R = 6371
      const dLat = (lat2 - lat1) * Math.PI / 180
      const dLng = (lng2 - lng1) * Math.PI / 180
      const a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) *
        Math.sin(dLng / 2) * Math.sin(dLng / 2)
      return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
    },

    getDialectKey(dialect) {
      const keyMap = {
        'henan': 'henan',
        'sichuan': 'sichuan',
        'yueyu': 'guangdong',
        'wuyu': 'jiangsu'
      }
      return keyMap[dialect] || 'henan'
    },

    onMarkerTap(e) {
      const markerId = e.detail.markerId
      const dialectKey = this.getDialectKey(this.data.dialect)
      const boundaryData = cityBoundaries[dialectKey]
      const variantsWithData = VARIANTS_WITH_DATA[this.data.dialect] || []

      if (boundaryData && boundaryData.cities[markerId]) {
        const city = boundaryData.cities[markerId]
        const hasData = variantsWithData.includes(city.variant)
        if (hasData) return
        this.setData({
          selectedRegion: city,
          showCallout: true,
          calloutData: {
            regionName: city.name,
            variantName: city.variant,
            dialectArea: city.dialectArea || '',
            progress: 0,
            learned: false,
            hasData: false
          }
        })
      }
    },

    onMapTap(e) {
      if (this.data.showCallout) {
        this.setData({ showCallout: false, selectedRegion: null })
        return
      }

      const dialectKey = this.getDialectKey(this.data.dialect)
      const boundaryData = cityBoundaries[dialectKey]
      const variantsWithData = VARIANTS_WITH_DATA[this.data.dialect] || []
      if (!boundaryData) return

      const tapLat = e.detail && e.detail.latitude
      const tapLng = e.detail && e.detail.longitude
      if (!tapLat || !tapLng) return

      let closestCity = null
      let closestDist = Infinity

      boundaryData.cities.forEach(city => {
        const hasData = variantsWithData.includes(city.variant)
        if (!hasData) return

        const cityCenter = CITY_CENTERS[city.variant]
        if (!cityCenter) return

        const dist = this.haversine(tapLat, tapLng, cityCenter.latitude, cityCenter.longitude)
        if (dist < closestDist) {
          closestDist = dist
          closestCity = city
        }
      })

      if (closestCity && closestDist < 50) {
        const progressInfo = this._progressMap && this._progressMap[closestCity.variant]
        const isLearned = this._learnedVariants && this._learnedVariants.has(closestCity.variant)

        this.setData({
          selectedRegion: closestCity,
          showCallout: true,
          calloutData: {
            regionName: closestCity.name,
            variantName: closestCity.variant,
            dialectArea: closestCity.dialectArea || '',
            progress: progressInfo ? progressInfo.progress : 0,
            learned: isLearned,
            hasData: true
          }
        })
      }
    },

    onCalloutLearn() {
      const city = this.data.selectedRegion
      if (!city) return

      this.setData({ showCallout: false, selectedRegion: null })

      this.triggerEvent('regionTap', {
        regionName: city.name,
        variant: city.variant,
        dialectArea: city.dialectArea
      })
    },

    onCalloutClose() {
      this.setData({ showCallout: false, selectedRegion: null })
    },

    onLocateMe() {
      const that = this
      wx.getLocation({
        type: 'gcj02',
        success(res) {
          that.qqmap.reverseGeocoder({
            location: { latitude: res.latitude, longitude: res.longitude },
            success(geoRes) {
              const address = geoRes.result.address_component
              const province = address.province || ''
              const dialectMap = {
                '河南省': 'henan',
                '四川省': 'sichuan',
                '广东省': 'yueyu',
                '江苏省': 'wuyu',
                '上海市': 'wuyu',
                '浙江省': 'wuyu'
              }
              const detectedDialect = dialectMap[province]
              if (detectedDialect && detectedDialect !== that.data.dialect) {
                that.triggerEvent('dialectDetect', { dialect: detectedDialect, province: province })
              }
            }
          })
          that.setData({
            latitude: res.latitude,
            longitude: res.longitude,
            scale: 8
          })
        },
        fail() {
          wx.showToast({ title: '无法获取位置', icon: 'none' })
        }
      })
    }
  }
})
