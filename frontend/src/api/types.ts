import type { components, operations } from './generated/schema'

export type Schema<Name extends keyof components['schemas']> = components['schemas'][Name]
export type Query<Operation extends keyof operations> = NonNullable<operations[Operation]['parameters']['query']>

type ContractOperation = keyof operations
type SuccessfulResponse<Operation extends ContractOperation> = operations[Operation]['responses'][
  Extract<keyof operations[Operation]['responses'], 200 | 201 | 202 | 204>
]
type ResponseData<Response> = Response extends { content: { 'application/json': { data: infer Data } } }
  ? Data
  : Response extends { content?: never } ? undefined : never

export type Result<Operation extends ContractOperation> = ResponseData<SuccessfulResponse<Operation>>
export type JsonBody<Operation extends ContractOperation> = NonNullable<operations[Operation]['requestBody']> extends {
  content: { 'application/json': infer Body }
} ? Body : never
