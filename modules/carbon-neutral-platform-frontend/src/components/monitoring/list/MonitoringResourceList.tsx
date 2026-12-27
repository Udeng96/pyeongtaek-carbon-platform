import type { MonitoringResourceItem } from '@/api/statsBackend'
import { DecoTitle } from '../../common/common-component'
import ResourceItem from './item/ResourceItem'
const HEADER_LIST = [
  {
    name: '데이터명',
    w: 'w-35',
    sort: true,
  },
  {
    name: '위치',
    w: 'w-15',
    sort: true,
  },
  {
    name: '최근 수신 시간',
    w: 'w-[122px]',
    sort: true,
  },
  {
    name: '상태 사유',
    w: 'w-[286px]',
    sort: false,
  },
]
type Props = {
  resourceList?: MonitoringResourceItem[]
  selectedItem?: MonitoringResourceItem | null
  onSelect?: (item: MonitoringResourceItem | null) => void
  filterLabel?: string
  filterCount?: number
  sort: { index: number; asc: boolean } | null
  onSort: (index: number) => void
}
function MonitoringResourceList({
  resourceList = [],
  selectedItem,
  onSelect,
  filterLabel,
  filterCount,
  sort,
  onSort,
}: Props) {
  return (
    <div className="flex min-h-0 flex-1 flex-col gap-y-4">
      <div className="ct-row shrink-0 gap-x-2">
        <DecoTitle text="데이터 리소스 목록" />
        {filterLabel && (
          <p className="text-14 font-semiBold text-neutral-800">
            {filterLabel}
            <span className="pl-1">({filterCount ?? 0})</span>
          </p>
        )}
      </div>
      <div>
        <div className="ct-row h-9 shrink-0 gap-x-3 px-3 py-2.5 text-neutral-700">
          {HEADER_LIST.map((item, i) => (
            <div
              key={i}
              onClick={() => item.sort && onSort(i)}
              className={`${item.w} ct-row text-14 shrink-0 gap-x-0.5 truncate leading-5 text-neutral-800 ${item.sort ? 'cursor-pointer' : ''}`}
            >
              <p className="truncate">{item.name}</p>
              {item.sort && (
                <i
                  className={`bg-arrowDown-gray bg-full size-3 shrink-0 ${sort?.index === i && sort.asc ? 'rotate-180' : ''}`}
                />
              )}
            </div>
          ))}
        </div>
        <ul className="ct-scroll h-[calc(var(--app-h)-(1080px-320px))] min-h-16">
          <div className="flex flex-col gap-y-1">
            {resourceList.length === 0 && (
              <li className="py-8 text-center text-14 text-neutral-600">
                해당 기간에 조회된 이력이 없습니다.
              </li>
            )}
            {resourceList.map((item, i) => (
              <ResourceItem
                key={item.id ?? i}
                name={item.name}
                location={item.location}
                time={item.time}
                desc={item.desc}
                isActive={selectedItem === item}
                onClick={() => onSelect?.(selectedItem === item ? null : item)}
              />
            ))}
          </div>
        </ul>
      </div>
    </div>
  )
}
export default MonitoringResourceList
