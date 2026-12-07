import type { components, operations } from './generated/schema'

export type Schema<Name extends keyof components['schemas']> = components['schemas'][Name]
export type Query<Operation extends keyof operations> = NonNullable<operations[Operation]['parameters']['query']>

type ContractOperation = keyof operations
type SuccessfulResponse<Operation extends ContractOperation> = operations[Operation]['responses'][
  Extract<keyof operations[Operation]['responses'], 200 | 201 | 202 | 204>
]
type ResponseData<Response> = Response extends { content: infer Content }
  ? Content[keyof Content] extends { data?: infer Data }
    ? unknown extends Data ? void : NonNullable<Data>
    : never
  : void

export type Result<Operation extends ContractOperation> = ResponseData<SuccessfulResponse<Operation>>
export type JsonBody<Operation extends ContractOperation> = NonNullable<operations[Operation]['requestBody']> extends {
  content: { 'application/json': infer Body }
} ? Body : never
