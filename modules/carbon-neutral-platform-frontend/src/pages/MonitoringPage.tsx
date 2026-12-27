import { defaultDateRange } from '../components/common/dateRange'
import { Toast } from '../components/common/modal/Toast'
import type { MonitoringParams } from '../api/statsBackend'
import { useState, useMemo, useEffect } from 'react'
import type { MonitoringResourceItem } from '../api/statsBackend'
import { downloadExcel } from '../lib/excel'
import Pagination from '../components/common/Pagination'
import MonitoringHeader from '../components/monitoring/header/MonitoringHeader'
import MonitoringHeatmap from '../components/monitoring/heat/MonitoringHeatmap'
import MonitoringResourceList from '../components/monitoring/list/MonitoringResourceList'
import MonitoringMap from '../components/monitoring/MonitoringMap'
import MonitoringSummaryBar from '../components/monitoring/summary/MonitoringSummaryBar'
import { useMonitoringStats } from '../api/statsBackend'
import type { MonitoringFacility } from '../components/monitoring/monitoringColors'
const PAGE_SIZE = 15
// 히트맵 컬럼 인덱스 → 장비 종류. 백엔드 DeviceHealthService.TYPES 와 순서가 같아야 한다.
const COLUMN_TYPE_MAP: Record<number, MonitoringFacility> = {
  0: 'building',
  1: 'solar',
  2: 'pet',
}
const COLUMN_LABEL_MAP: Record<number, string> = {
  0: '그린 빌딩',
  1: '태양광',
  2: 'PET 수거기',
}
// 히트맵 행 인덱스 → status 값
const ROW_STATUS_MAP: Record<number, 'normal' | 'error' | 'no-receive'> = {
  0: 'normal',
  1: 'error',
  2: 'no-receive',
}
const ROW_LABEL_MAP: Record<number, string> = {
  0: '정상',
  1: '오류',
  2: '미수신',
}
function MonitoringPage() {
  const [params, setParams] = useState<MonitoringParams>(() => {
    const { start, end } = defaultDateRange('day', 90)
    const format = (date: Date) =>
      `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
    return { from: format(start), to: format(end), periodType: 'daily' }
  })
  const { data: monitoringStats } = useMonitoringStats(params)
  const [error, setError] = useState<{ message: string } | null>(null)
  useEffect(() => {
    if (!error) return
    const timer = window.setTimeout(() => setError(null), 3000)
    return () => window.clearTimeout(timer)
  }, [error])
  const [sort, setSort] = useState<{ index: number; asc: boolean } | null>(null)
  const apply = (start: Date | null, end: Date | null, period: '일간' | '월간') => {
    let next: MonitoringParams = {}
    if (start || end) {
      if (!start || !end) {
        setError({ message: '시작일과 종료일을 선택해 주세요.' })
        return
      }
      const from = new Date(
        start.getFullYear(),
        start.getMonth(),
        period === '일간' ? start.getDate() : 1,
      )
      const last = new Date(
        end.getFullYear(),
        period === '일간' ? end.getMonth() : end.getMonth() + 1,
        period === '일간' ? end.getDate() : 0,
      )
      const now = new Date()
      const to = last > now ? new Date(now.getFullYear(), now.getMonth(), now.getDate()) : last
      if (to < from) {
        setError({ message: '조회 기간을 확인해 주세요.' })
        return
      }
      const count =
        period === '월간'
          ? (end.getFullYear() - start.getFullYear()) * 12 + end.getMonth() - start.getMonth() + 1
          : Math.round(
              (Date.UTC(end.getFullYear(), end.getMonth(), end.getDate()) -
                Date.UTC(start.getFullYear(), start.getMonth(), start.getDate())) /
                86400000,
            ) + 1
      if (count > (period === '월간' ? 6 : 90)) {
        setError({ message: '검색가능한 기간수를 초과했습니다.' })
        return
      }
      const format = (d: Date) =>
        `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
      next = {
        from: format(from),
        to: format(to),
        periodType: period === '월간' ? 'monthly' : 'daily',
      }
    }
    setError(null)
    setParams(next)
    setCurrentPage(1)
    setSelectedItem(null)
  }
  const [currentPage, setCurrentPage] = useState(1)
  const [selectedItem, setSelectedItem] = useState<MonitoringResourceItem | null>(null)
  const [heatmapSelected, setHeatmapSelected] = useState<[number, number]>([0, 0])
  const resourceList = useMemo(() => monitoringStats?.resourceList ?? [], [monitoringStats])
  // 히트맵 선택 셀 기준으로 리스트 필터링
  const filteredList = useMemo(() => {
    const [ri, ci] = heatmapSelected
    const targetType = COLUMN_TYPE_MAP[ci]
    const targetStatus = ROW_STATUS_MAP[ri]
    if (!targetType || !targetStatus) return resourceList
    return resourceList.filter((item) => item.type === targetType && item.status === targetStatus)
  }, [resourceList, heatmapSelected])
  // 필터 라벨 "#그린 빌딩, #정상"
  const filterLabel = useMemo(() => {
    const [ri, ci] = heatmapSelected
    const colLabel = monitoringStats?.heatmap.columns?.[ci] ?? COLUMN_LABEL_MAP[ci] ?? ''
    const rowLabel = ROW_LABEL_MAP[ri] ?? ''
    return `#${colLabel}, #${rowLabel}`
  }, [heatmapSelected, monitoringStats])
  const totalPages = Math.max(1, Math.ceil(filteredList.length / PAGE_SIZE))
  const sortedList = useMemo(() => {
    if (!sort) return filteredList
    const keys = ['name', 'location', 'receivedAt'] as const
    return [...filteredList].sort((a, b) => {
      const key = keys[sort.index]
      const left = key === 'receivedAt' ? (a.receivedAt ?? a.time) : a[key]
      const right = key === 'receivedAt' ? (b.receivedAt ?? b.time) : b[key]
      return left.localeCompare(right, 'ko', { numeric: true }) * (sort.asc ? 1 : -1)
    })
  }, [filteredList, sort])
  const pagedList = useMemo(
    () =>
      sortedList.slice(
        (Math.min(currentPage, totalPages) - 1) * PAGE_SIZE,
        Math.min(currentPage, totalPages) * PAGE_SIZE,
      ),
    [sortedList, currentPage, totalPages],
  )
  const handleDownload = () => {
    const columns = [
      { key: 'name', label: '데이터명' },
      { key: 'location', label: '위치' },
      { key: 'time', label: '최근 수신 시간' },
      { key: 'status', label: '상태' },
      { key: 'desc', label: '상태 사유' },
    ]
    const rows = sortedList.map((item) => ({
      name: item.name,
      location: item.location,
      time: item.time,
      status: { normal: '정상', error: '오류', 'no-receive': '미수신' }[item.status],
      desc: item.desc,
    }))
    downloadExcel(rows, columns, '데이터모니터링_리소스목록')
  }
  const handleSelectItem = (item: MonitoringResourceItem | null) => {
    setSelectedItem(item)
    if (item) {
      const idx = sortedList.indexOf(item)
      if (idx >= 0) {
        setCurrentPage(Math.floor(idx / PAGE_SIZE) + 1)
      }
    }
  }
  return (
    <main className="flex flex-col gap-y-6 overflow-hidden bg-neutral-200 p-6">
      <MonitoringHeader onDownload={handleDownload} onApply={apply} />
      {error && (
        <Toast situation="warning" message={error.message} onClose={() => setError(null)} />
      )}
      <div className="flex flex-1 gap-x-6">
        <div className="flex w-177 flex-col gap-y-6">
          <MonitoringSummaryBar
            total={monitoringStats?.summary.total}
            normal={monitoringStats?.summary.normal}
            error={monitoringStats?.summary.error}
            inactive={monitoringStats?.summary.inactive}
          />
          <div className="rounded-12 flex flex-1 flex-col gap-y-6 overflow-hidden border border-neutral-300 bg-neutral-100 p-5">
            <MonitoringHeatmap
              periodLabel={params.from && params.to ? `${params.from}~${params.to}` : '전체'}
              rows={monitoringStats?.heatmap.rows}
              columns={monitoringStats?.heatmap.columns ?? Object.values(COLUMN_LABEL_MAP)}
              selected={heatmapSelected}
              onSelect={(ri, ci) => {
                setHeatmapSelected([ri, ci])
                setCurrentPage(1)
                setSelectedItem(null)
              }}
            />
            <MonitoringResourceList
              resourceList={pagedList}
              selectedItem={selectedItem}
              onSelect={handleSelectItem}
              filterLabel={filterLabel}
              filterCount={filteredList.length}
              sort={sort}
              onSort={(index) => {
                setSort({ index, asc: sort?.index === index ? !sort.asc : false })
                setCurrentPage(1)
              }}
            />
            <Pagination
              currentPage={currentPage}
              totalPages={totalPages}
              onPageChange={setCurrentPage}
            />
          </div>
        </div>
        <MonitoringMap
          resourceList={filteredList}
          selectedItem={selectedItem}
          onSelectItem={handleSelectItem}
        />
      </div>
    </main>
  )
}
export default MonitoringPage
