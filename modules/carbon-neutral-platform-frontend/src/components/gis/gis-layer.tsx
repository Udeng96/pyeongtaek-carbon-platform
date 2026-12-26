import { ReactNode } from 'react'
import { ToastClose } from '../common/common-component'

// ─── 공통 헬퍼 ──────────────────────────────────────────────────────────────

const LayerTail = ({ fill = '#FCFCFC' }: { fill?: string }) => (
  <i className="absolute top-[calc(100%-1px)] left-1/2 -translate-x-1/2">
    <svg xmlns="http://www.w3.org/2000/svg" width="31" height="16" viewBox="0 0 31 16" fill="none">
      <path d="M30.5 0H0.5L14.9296 15L30.5 0Z" fill={fill} />
      <path d="M0.5 0.5L15 15L30.5 0.5" stroke="#E6E6E6" strokeLinecap="round" />
    </svg>
  </i>
)

const InfoRow = ({
  label,
  labelWidth = 'w-17.5',
  children,
}: {
  label: string
  labelWidth?: string
  children: ReactNode
}) => (
  <div className="flex items-start gap-x-1 leading-[18px]">
    <p className={`text-13 tracking-28 shrink-0 text-neutral-700 ${labelWidth}`}>{label}</p>
    <div className="min-w-0 flex-1">{children}</div>
  </div>
)

const InfoValue = ({ value }: { value: string | ReactNode }) =>
  typeof value === 'string' ? (
    <p className="text-13 tracking-28 font-medium break-all text-neutral-800">{value}</p>
  ) : (
    <>{value}</>
  )

// ─── 기반 컴포넌트 ────────────────────────────────────────────────────────────

export type LayerRow = {
  label: string
  labelWidth?: string
  value: string | ReactNode
}

type GisLayerBaseProps = {
  title: string
  onClose?: () => void
  className?: string
  width?: string
  bg?: string
  tail?: boolean
  tailFill?: string
  zIndex?: string
  rows: LayerRow[]
  children?: ReactNode
}

function GisLayerBase({
  title,
  onClose,
  className,
  width = 'w-75',
  bg = 'bg-neutral-100',
  tail = true,
  tailFill = '#FCFCFC',
  zIndex = 'z-gis',
  rows,
  children,
}: GisLayerBaseProps) {
  const cardRounded = tail ? 'rounded-10' : 'rounded-8'

  return (
    <div className={`${zIndex} absolute flex ${width} flex-col items-center ${className ?? ''}`}>
      <div
        className={`${cardRounded} shadow-layer flex w-full flex-col overflow-hidden border border-neutral-300 ${bg}`}
      >
        <div className="ct-row justify-between gap-x-3 border-b border-neutral-300 px-3 py-2.5">
          <p className="text-14 min-w-0 flex-1 truncate leading-[18px] font-medium text-neutral-800">
            {title}
          </p>
          <ToastClose onClick={onClose} />
        </div>
        <div className="flex flex-col gap-y-2.5 p-5">
          <div className="flex flex-col gap-y-2">
            {rows.map(({ label, labelWidth, value }) => (
              <InfoRow key={label} label={label} labelWidth={labelWidth}>
                <InfoValue value={value} />
              </InfoRow>
            ))}
          </div>
          {children}
        </div>
      </div>
      {tail && <LayerTail fill={tailFill} />}
    </div>
  )
}

// ─── 건물 레이어 ───────────────────────────────────────────────────────────────

type GisLayerProps = {
  title: string
  danjiName: string
  address: string
  completionDate: string
  onClose?: () => void
  onDetail?: () => void
  className?: string
}

function GisLayer({
  title,
  danjiName,
  address,
  completionDate,
  onClose,
  onDetail,
  className,
}: GisLayerProps) {
  const rows: LayerRow[] = [
    { label: '단지명', value: danjiName },
    { label: '위치', value: address },
    { label: '준공일', value: completionDate },
  ]

  return (
    <GisLayerBase title={title} onClose={onClose} className={className} rows={rows}>
      <button type="button" className="ct-btn-primary w-full" onClick={onDetail}>
        건물 정보 상세 보기
      </button>
    </GisLayerBase>
  )
}

export default GisLayer

// ─── 탄소포집기 레이어 ────────────────────────────────────────────────────────

type GisLayerCarbonProps = {
  title?: string
  id: string
  address: string
  lat: string
  lng: string
  amount: string
  amountUnit?: string
  extraRows?: LayerRow[]
  children?: ReactNode
  temperature: string
  humidity: string
  onClose?: () => void
  className?: string
}

export function GisLayerCarbon({
  title = '탄소포집기 정보',
  id,
  address,
  lat,
  lng,
  amount,
  amountUnit = 'tCO₂',
  extraRows = [],
  children,
  temperature,
  humidity,
  onClose,
  className,
}: GisLayerCarbonProps) {
  const rows: LayerRow[] = [
    { label: '고유 ID', value: id },
    {
      label: '위치',
      value: (
        <div className="flex flex-col gap-y-1">
          <InfoValue value={address} />
          <div className="ct-row gap-x-1.5">
            <p className="text-13 tracking-28 text-neutral-700">위도</p>
            <InfoValue value={lat} />
          </div>
          <div className="ct-row gap-x-1.5">
            <p className="text-13 tracking-28 text-neutral-700">경도</p>
            <InfoValue value={lng} />
          </div>
        </div>
      ),
    },
    {
      label: '포집량',
      value: (
        <p className="text-13 tracking-28 font-medium text-neutral-800">
          {amount}
          <span className="text-10 tracking-2 pl-0.5 text-neutral-700">{amountUnit}</span>
        </p>
      ),
    },
    {
      label: '온/습도',
      value: (
        <div className="flex flex-col gap-y-1">
          <div className="ct-row gap-x-1.5">
            <p className="text-13 tracking-28 text-neutral-700">온도</p>
            <p className="text-13 tracking-28 font-medium text-neutral-800">
              {temperature}
              <span className="text-10 tracking-2 text-neutral-700">℃</span>
            </p>
          </div>
          <div className="ct-row gap-x-1.5">
            <p className="text-13 tracking-28 text-neutral-700">습도</p>
            <p className="text-13 tracking-28 font-medium text-neutral-800">
              {humidity}
              <span className="text-10 tracking-2 text-neutral-700">%</span>
            </p>
          </div>
        </div>
      ),
    },
  ]

  return (
    <GisLayerBase
      title={title}
      onClose={onClose}
      className={className}
      tail={false}
      rows={[...rows, ...extraRows]}
    >
      {children}
    </GisLayerBase>
  )
}

// ─── 토양 IoT 레이어 ──────────────────────────────────────────────────────────

type SoilGroup = { labels: string[]; values: string[] }

type GisLayerSoilProps = {
  title?: string
  id: string
  location: string
  area: string
  soilType: string
  fieldType: string
  soilGroups: SoilGroup[]
  onClose?: () => void
  className?: string
}

export function GisLayerSoil({
  title = '토양 IoT 정보',
  id,
  location,
  area,
  soilType,
  fieldType,
  soilGroups,
  onClose,
  className,
}: GisLayerSoilProps) {
  const rows: LayerRow[] = [
    { label: '고유 ID', value: id },
    { label: '위치', value: location },
    {
      label: '면적',
      value: (
        <p className="text-13 tracking-28 font-medium text-neutral-800">
          {area}
          <span className="text-10 tracking-2 pl-0.5 text-neutral-700">㎡</span>
        </p>
      ),
    },
    { label: '토양 유형', value: soilType },
    { label: '경지 구분', value: fieldType },
    {
      label: '토양 성분',
      value: (
        <div className="flex flex-col">
          {soilGroups.map((group, i) => (
            <div key={i}>
              <div className="bg-primary-100 flex items-center gap-x-1 border-b border-neutral-300 px-2.5 py-2.5">
                {group.labels.map((l) => (
                  <p key={l} className="text-14 text-primary-600 w-[62px] shrink-0">
                    {l}
                  </p>
                ))}
              </div>
              <div className="flex items-center gap-x-1 border-b border-neutral-400 bg-white px-2.5 py-2.5">
                {group.values.map((val, j) => (
                  <p key={j} className="text-14 w-[62px] shrink-0 font-medium text-neutral-900">
                    {val}
                  </p>
                ))}
              </div>
            </div>
          ))}
        </div>
      ),
    },
  ]

  return (
    <GisLayerBase
      title={title}
      onClose={onClose}
      className={className}
      width="w-auto"
      bg="bg-white"
      tail={false}
      rows={rows}
    />
  )
}

// ─── 비오톱 정보 레이어 ─────────────────────────────────────────────────────

type GisLayerBiotopeProps = {
  title?: string
  address: string
  biotopeName: string
  biotopeArea: string
  treeCarbonTotal: string
  onClose?: () => void
  className?: string
}

export function GisLayerBiotope({
  title = '비오톱 정보',
  address,
  biotopeName,
  biotopeArea,
  treeCarbonTotal,
  onClose,
  className,
}: GisLayerBiotopeProps) {
  const rows: LayerRow[] = [
    { label: '주소', labelWidth: 'w-[110px]', value: address },
    { label: '비오톱 명', labelWidth: 'w-[110px]', value: biotopeName },
    {
      label: '비오톱 면적',
      labelWidth: 'w-[110px]',
      value: (
        <p className="text-13 tracking-28 font-medium text-neutral-800">
          {biotopeArea}
          <span className="text-10 tracking-2 pl-0.5 text-neutral-700">m²</span>
        </p>
      ),
    },
    {
      label: '수목 탄소저장 총량',
      labelWidth: 'w-[110px]',
      value: (
        <p className="text-13 tracking-28 font-medium text-neutral-800">
          {treeCarbonTotal}
          <span className="text-10 tracking-2 pl-0.5 text-neutral-700">tC</span>
        </p>
      ),
    },
  ]

  return (
    <GisLayerBase
      title={title}
      onClose={onClose}
      className={className}
      bg="bg-white"
      tail={false}
      rows={rows}
    />
  )
}

// ─── 토양 탄소저장 정보 레이어 ─────────────────────────────────────────────

type GisLayerSoilInfoProps = {
  title?: string
  address: string
  soilCarbonPerUnit: string
  onClose?: () => void
  className?: string
}

export function GisLayerSoilInfo({
  title = '토양 탄소저장 정보',
  address,
  soilCarbonPerUnit,
  onClose,
  className,
}: GisLayerSoilInfoProps) {
  const rows: LayerRow[] = [
    { label: '주소', labelWidth: 'w-[154px]', value: address },
    {
      label: '단위면적당 토양 탄소저장 값',
      labelWidth: 'w-[154px]',
      value: (
        <p className="text-13 tracking-28 font-medium text-neutral-800">
          {soilCarbonPerUnit}
          <span className="text-10 tracking-2 pl-0.5 text-neutral-700">kgC/m²</span>
        </p>
      ),
    },
  ]

  return (
    <GisLayerBase
      title={title}
      onClose={onClose}
      className={className}
      width="w-[315px]"
      bg="bg-white"
      tail={false}
      rows={rows}
    />
  )
}

// ─── 데이터 상태 확인 레이어 ────────────────────────────────────────────────────────

export type DataStatusType = 'normal' | 'error' | 'no-receive'
type RequestState = 'idle' | 'pending' | 'done'

const DATA_STATUS_CONFIG: Record<
  DataStatusType,
  { label: string; dotClass: string; tagClass: string }
> = {
  normal: {
    label: '정상',
    dotClass: 'bg-legend-green',
    tagClass: 'bg-[rgba(7,163,48,0.2)]',
  },
  error: {
    label: '오류',
    dotClass: 'bg-legend-red',
    tagClass: 'bg-[rgba(227,53,53,0.2)]',
  },
  'no-receive': {
    label: '미수신',
    dotClass: 'bg-legend-black',
    tagClass: 'bg-[rgba(130,138,148,0.2)]',
  },
}

type GisLayerDataStatusProps = {
  status: DataStatusType
  title: string
  occurredAt: string
  location: string
  dataType: string
  group: string
  reason: string
  interval: string
  department: string
  onClose?: () => void
  onRequest?: () => void
  requestState?: RequestState
  hasError?: boolean
  className?: string
}

export function GisLayerDataStatus({
  status,
  title,
  occurredAt,
  location,
  dataType,
  group,
  reason,
  interval,
  department,
  onClose,
  onRequest,
  requestState = 'idle',
  hasError,
  className,
}: GisLayerDataStatusProps) {
  const { label, dotClass, tagClass } = DATA_STATUS_CONFIG[status]

  const infoRows = [
    { label: '최근 수신 시각', value: occurredAt },
    { label: '위치', value: location },
    { label: '데이터 유형', value: dataType },
    { label: '소속 그룹', value: group },
    { label: '상태 사유', value: reason },
    { label: '수집 주기', value: interval },
    { label: '담당 부서', value: department },
  ]

  const btnLabel =
    requestState === 'pending'
      ? '재요청 중...'
      : requestState === 'done'
        ? '재요청 완료'
        : '재요청 하기'

  return (
    <div
      className={`z-gis rounded-16 absolute bottom-6 left-6 flex w-98 flex-col gap-y-3 border-2 border-neutral-400 bg-white p-6 ${className ?? ''}`}
    >
      {hasError ? (
        <div className="ct-center min-h-78 flex-col gap-y-4">
          <p className="text-14 text-center leading-5 text-neutral-600">
            데이터를 불러올 수 없습니다.
            <br />
            인터넷 연결을 확인 후 다시 시도해 주세요.
          </p>
          <button type="button" className="group ct-btn-normal ct-btc w-26">
            <i className="bg-reload-20 group-hover:bg-reload-color" /> 다시 시도
          </button>
        </div>
      ) : (
        <>
          <div className="ct-row justify-between gap-x-3">
            <div className="ct-row h-[30px] min-w-0 gap-x-2">
              <div
                className={`ct-row rounded-6 h-[26px] min-w-[54px] shrink-0 gap-x-0.5 px-2 py-1 ${tagClass}`}
              >
                <i className={`bg-full size-3 shrink-0 ${dotClass}`} />
                <span className="text-13 tracking-28 font-medium text-neutral-800">{label}</span>
              </div>

              <p className="text-16 min-w-0 flex-1 truncate font-medium text-neutral-800">
                {title}
              </p>
            </div>
            <ToastClose onClick={onClose} />
          </div>

          <div className="h-px bg-neutral-300" />

          <div className="flex flex-col gap-y-3">
            {infoRows.map(({ label: rowLabel, value }) => (
              <div key={rowLabel} className="flex items-start gap-x-4 leading-[18px]">
                <div className="ct-row w-22 shrink-0 gap-x-1.5 overflow-hidden">
                  <span className="size-[3px] shrink-0 rounded-full bg-neutral-600" />
                  <p className="text-13 tracking-28 truncate text-neutral-600">{rowLabel}</p>
                </div>
                <p className="text-13 tracking-28 min-w-0 flex-1 text-neutral-800">{value}</p>
              </div>
            ))}
          </div>

          <button
            type="button"
            className="ct-btn-normal w-[130px] self-end"
            onClick={onRequest}
            disabled={!onRequest || requestState !== 'idle'}
          >
            {btnLabel}
          </button>
        </>
      )}
    </div>
  )
}

// ─── 수거로봇 레이어 ─────────────────────────────────────────────────────────

/**
 * 운행 상태 코드. 규격서 1.5판 3장의 '의미' 를 그대로 쓴다.
 *
 * <p>CHARGING 을 '충전 중' 으로만 적으면 안 된다. 규격서 판정 기준이
 * "스테이션에 도킹했거나 충전 중" 이라서, 도킹만 하고 충전은 끝난 로봇도 CHARGING 이다.
 * OFFLINE 도 전원이 아니라 통신 문제다 ("5분 넘게 로봇 정보를 받지 못함").
 *
 * <p>규격서에 없는 코드는 서버가 UNKNOWN 으로 바꿔 보낸다.
 */
const ROBOT_STATUS_LABEL: Record<string, string> = {
  MOVING: '운행 중',
  STOPPED: '정지',
  STANDBY: '기지 대기',
  CHARGING: '도킹·충전',
  OFFLINE: '통신 끊김',
  UNKNOWN: '판정 불가',
}

/** '2000-01-01T10:15:03.120417' → '2000-01-01 10:15' */
const formatRobotReceivedAt = (raw: string | null) => {
  if (!raw) return '—'
  const [date, time] = raw.split('T')
  if (!date || !time) return raw
  return `${date} ${time.slice(0, 5)}`
}

type GisLayerRobotProps = {
  id: string
  live: boolean
  status: string
  lat: number | null
  lon: number | null
  battery: number | null
  updatedAt: string | null
  lastKnownPosition: boolean
  onClose?: () => void
  className?: string
}

/**
 * 수거로봇 팝업. 페트랑이 ID·위치·상태만 주므로 이름도 주소도 사진도 없다.
 *
 * <p>수신 상태와 로봇 상태는 다른 것이다. 수신 상태는 우리가 페트랑한테서 값을
 * 받았는지이고, 로봇 상태는 로봇이 꺼졌는지 도는지다.
 */
export function GisLayerRobot({
  id,
  live,
  status,
  lat,
  lon,
  battery,
  updatedAt,
  lastKnownPosition,
  onClose,
  className,
}: GisLayerRobotProps) {
  const rows: LayerRow[] = [
    { label: '로봇 ID', value: id },
    {
      label: '수신 상태',
      value: live ? (
        <InfoValue value="수신" />
      ) : (
        <div className="flex flex-col gap-y-0.5">
          <span className="rounded-4 text-13 w-fit bg-red-50 px-1.5 py-0.5 font-bold text-red-600">
            미수신
          </span>
          <p className="text-11 tracking-2 text-neutral-600">마지막 수신 이후 응답 없음</p>
        </div>
      ),
    },
    { label: '로봇 상태', value: ROBOT_STATUS_LABEL[status] ?? '판정 불가' },
    { label: '수신 시각', value: formatRobotReceivedAt(updatedAt) },
    {
      label: '위치',
      value:
        lat == null || lon == null ? (
          <p className="text-13 tracking-28 font-medium text-neutral-600">위치 미확인</p>
        ) : (
          <div className="flex flex-col gap-y-1">
            <div className="ct-row gap-x-1.5">
              <p className="text-13 tracking-28 text-neutral-700">위도</p>
              <InfoValue value={lat.toFixed(6)} />
            </div>
            <div className="ct-row gap-x-1.5">
              <p className="text-13 tracking-28 text-neutral-700">경도</p>
              <InfoValue value={lon.toFixed(6)} />
            </div>
            {lastKnownPosition && (
              <p className="text-11 tracking-2 text-red-600">마지막 수신 위치</p>
            )}
          </div>
        ),
    },
    { label: '배터리', value: battery == null ? '—' : `${battery}%` },
  ]

  return (
    <GisLayerBase
      title="수거로봇 정보"
      onClose={onClose}
      className={className}
      tail={false}
      rows={rows}
    />
  )
}