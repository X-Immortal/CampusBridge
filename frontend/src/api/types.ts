import type { components, operations } from './generated/schema'

export type Schema<Name extends keyof components['schemas']> = components['schemas'][Name]
export type Query<Operation extends keyof operations> = NonNullable<operations[Operation]['parameters']['query']>
