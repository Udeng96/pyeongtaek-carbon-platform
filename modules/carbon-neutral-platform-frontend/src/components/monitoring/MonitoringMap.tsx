import { useEffect, useRef } from 'react'
import * as Cesium from 'cesium'
import { MapView } from '../map/MapView'
import { GisLayerDataStatus } from '../gis/gis-layer'
import GisLegend from '../gis/GisLegend'
import { useMapStore } from '../../store/mapStore'
import greenMarker from '@/assets/images/ic/ic_legend-green-default_fill_normal_color_16.svg'
import solarMarker from '@/assets/images/ic/ic_legend-red-default_fill_normal_color_16.svg'
import petMarker from '@/assets/images/ic/ic_legend-black-default_fill_normal_color_16.svg'
import iotMarker from '@/assets/images/ic/ic_legend-soil-iot_fill_normal_color_24.svg'
const MARKER_ICONS = { building: greenMarker, solar: solarMarker, pet: petMarker, iot: iotMarker }
import type { MonitoringResourceItem } from '../../api/statsBackend'
const legendItems = [
  { label: '그린빌딩', iconClass: 'bg-legend-green' },
  { label: '태양광', iconClass: 'bg-legend-red' },
  { label: 'PET', iconClass: 'bg-legend-black' },
]
type Props = {
  resourceList?: MonitoringResourceItem[]
  selectedItem?: MonitoringResourceItem | null
  onSelectItem?: (item: MonitoringResourceItem | null) => void
}
function MonitoringMap({ resourceList = [], selectedItem, onSelectItem }: Props) {
  const { map, set3DView } = useMapStore()
  const dsRef = useRef<Cesium.CustomDataSource | null>(null)
  const entityItemMap = useRef<Map<Cesium.Entity, MonitoringResourceItem>>(new Map())
  const clickHandlerRef = useRef<Cesium.ScreenSpaceEventHandler | null>(null)
  // ─── 모니터링 페이지 진입 시 2D 고정 ───────────────────────────────────
  useEffect(() => {
    set3DView(false)
  }, [set3DView])
  // ─── 마커 생성 / 갱신 ──────────────────────────────────────────────────
  useEffect(() => {
    if (!map || map.isDestroyed()) return
    if (dsRef.current) {
      map.dataSources.remove(dsRef.current)
      dsRef.current = null
    }
    entityItemMap.current.clear()
    const located = resourceList.filter(
      (item): item is MonitoringResourceItem & { lat: number; lng: number } =>
        item.lat != null &&
        item.lng != null &&
        Number.isFinite(item.lat) &&
        Number.isFinite(item.lng) &&
        Math.abs(item.lat) <= 90 &&
        Math.abs(item.lng) <= 180,
    )
    if (located.length === 0) return
    const ds = new Cesium.CustomDataSource('monitoringMarkers')
    // 겹치는 데이터도 범례와 동일한 아이콘 하나로 표시한다.
    ds.clustering.enabled = true
    ds.clustering.pixelRange = 24
    ds.clustering.minimumClusterSize = 2
    ds.clustering.clusterEvent.addEventListener(
      (
        entities: Cesium.Entity[],
        cluster: {
          billboard: Cesium.Billboard
          label: Cesium.Label
          point: Cesium.PointPrimitive
        },
      ) => {
        cluster.point.show = false
        cluster.label.show = false
        cluster.billboard.show = true
        const type = entityItemMap.current.get(entities[0])?.type ?? 'building'
        cluster.billboard.image = MARKER_ICONS[type]
        cluster.billboard.width = 24
        cluster.billboard.height = 24
        cluster.billboard.disableDepthTestDistance = Number.POSITIVE_INFINITY
        cluster.billboard.id = entities[0]
      },
    )
    located.forEach((item) => {
      const entity = ds.entities.add({
        name: item.name,
        position: Cesium.Cartesian3.fromDegrees(item.lng, item.lat),
        billboard: {
          image: MARKER_ICONS[item.type],
          width: 24,
          height: 24,
          heightReference: Cesium.HeightReference.CLAMP_TO_GROUND,
          disableDepthTestDistance: Number.POSITIVE_INFINITY,
        },
      })
      entityItemMap.current.set(entity, item)
    })
    let disposed = false
    void map.dataSources.add(ds).then(() => {
      if (disposed || map.isDestroyed()) {
        if (!map.isDestroyed()) map.dataSources.remove(ds)
        return
      }
      // 필터에 해당하는 실제 시설 위치가 첫 화면 안에 들어오도록 즉시 이동한다.
      const lngs = located.map((item) => item.lng)
      const lats = located.map((item) => item.lat)
      const west = Math.min(...lngs)
      const east = Math.max(...lngs)
      const south = Math.min(...lats)
      const north = Math.max(...lats)
      const padX = Math.max((east - west) * 0.15, 0.005)
      const padY = Math.max((north - south) * 0.15, 0.005)
      map.camera.setView({
        destination: Cesium.Rectangle.fromDegrees(
          west - padX,
          south - padY,
          east + padX,
          north + padY,
        ),
        orientation: { heading: 0, pitch: -Math.PI / 2, roll: 0 },
      })
      map.scene.requestRender()
    })
    dsRef.current = ds
    const entityMap = entityItemMap.current
    return () => {
      disposed = true
      if (!map.isDestroyed()) map.dataSources.remove(ds)
      dsRef.current = null
      entityMap.clear()
    }
  }, [map, resourceList])
  // ─── 선택된 마커 크기/테두리 강조 ─────────────────────────────────────
  useEffect(() => {
    entityItemMap.current.forEach((item, entity) => {
      if (!entity.billboard) return
      const isSelected = item === selectedItem
      entity.billboard.scale = new Cesium.ConstantProperty(isSelected ? 1.25 : 1)
    })
  }, [selectedItem])
  // ─── 선택 시 카메라 이동 ───────────────────────────────────────────────
  useEffect(() => {
    if (
      !map ||
      map.isDestroyed() ||
      !selectedItem ||
      selectedItem.lng == null ||
      selectedItem.lat == null ||
      !Number.isFinite(selectedItem.lng) ||
      !Number.isFinite(selectedItem.lat) ||
      Math.abs(selectedItem.lng) > 180 ||
      Math.abs(selectedItem.lat) > 90
    )
      return
    try {
      map.camera.flyToBoundingSphere(
        new Cesium.BoundingSphere(
          Cesium.Cartesian3.fromDegrees(selectedItem.lng, selectedItem.lat, 0),
          0,
        ),
        {
          duration: 0,
          offset: new Cesium.HeadingPitchRange(
            map.camera.heading,
            Cesium.Math.toRadians(-90),
            1500,
          ),
        },
      )
    } catch {
      /* viewer 파괴 후 무시 */
    }
  }, [map, selectedItem])
  // ─── 마커 클릭 핸들러 ─────────────────────────────────────────────────
  useEffect(() => {
    if (!map || map.isDestroyed()) return
    if (clickHandlerRef.current) {
      clickHandlerRef.current.destroy()
    }
    let handler: Cesium.ScreenSpaceEventHandler
    try {
      handler = new Cesium.ScreenSpaceEventHandler(map.scene.canvas)
    } catch {
      return
    }
    clickHandlerRef.current = handler
    handler.setInputAction((e: { position: Cesium.Cartesian2 }) => {
      if (map.isDestroyed()) return
      let picked: unknown
      try {
        picked = map.scene.pick(e.position)
      } catch {
        return
      }
      if (!Cesium.defined(picked) || !((picked as { id?: unknown }).id instanceof Cesium.Entity))
        return
      const item = entityItemMap.current.get((picked as { id: Cesium.Entity }).id)
      if (!item) return
      onSelectItem?.(selectedItem === item ? null : item)
    }, Cesium.ScreenSpaceEventType.LEFT_CLICK)
    return () => {
      handler.destroy()
      clickHandlerRef.current = null
    }
  }, [map, selectedItem, onSelectItem])
  return (
    <div className="rounded-16 relative flex-1 overflow-hidden border border-neutral-300">
      <MapView controls="minimal" />
      {selectedItem && (
        <GisLayerDataStatus
          status={selectedItem.status}
          title={selectedItem.name}
          occurredAt={selectedItem.time}
          location={selectedItem.location || '—'}
          dataType={
            { building: '그린 빌딩', solar: '태양광', pet: 'PET 수거기', iot: 'IoT' }[
              selectedItem.type
            ]
          }
          group="시설물 그룹"
          reason={selectedItem.desc}
          interval={selectedItem.type === 'iot' ? '1시간 간격 (매시 정각)' : '—'}
          department="—"
          onClose={() => onSelectItem?.(null)}
        />
      )}
      <GisLegend
        type="col"
        items={legendItems}
        className={selectedItem ? '!right-6 !top-6 !bottom-auto' : '!right-6'}
        defaultOpen={true}
      />
    </div>
  )
}
export default MonitoringMap
