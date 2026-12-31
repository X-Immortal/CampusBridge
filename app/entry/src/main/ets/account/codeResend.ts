export enum CodePurpose {
  Register = 'register',
  Reset = 'reset',
  Change = 'change'
}

export class CodeResend {
  private deadlines = new Map<string, number>()

  private key(purpose: CodePurpose, email: string): string {
    return purpose + ':' + email.trim().toLowerCase()
  }

  remember(purpose: CodePurpose, email: string, seconds: number, now = Date.now()): void {
    for (const [key, until] of this.deadlines) {
      if (until <= now) this.deadlines.delete(key)
    }
    this.deadlines.set(this.key(purpose, email), now + seconds * 1000)
  }

  remaining(purpose: CodePurpose, email: string, now = Date.now()): number {
    const until = this.deadlines.get(this.key(purpose, email)) ?? 0
    return Math.max(0, Math.ceil((until - now) / 1000))
  }

  clear(): void {
    this.deadlines.clear()
  }
}
