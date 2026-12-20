/**
 * @file	android_opntimer.c
 * @brief	Android wrapper of OPN timer with configurable timer scale for BGM-normal fast-forward
 */

#include <compiler.h>
#include <stdint.h>
#include <sound/opntimer.h>
#include <pccore.h>
#include <io/iocore.h>
#include <sound/fmboard.h>

/** IRQ */
static const UINT8 s_irqtable[4] = {0x03, 0x0d, 0x0a, 0x0c};

static volatile int s_android_opna_timer_scale = 1;

void android_opna_timer_set_scale(int scale)
{
	s_android_opna_timer_scale = (scale > 1) ? scale : 1;
}

int android_opna_timer_get_scale(void)
{
	return s_android_opna_timer_scale;
}

/**
 * Rise Timer-A
 * @param[in] opna The instance
 * @param[in] absolute If TRUE is absolute
 */
static void set_fmtimeraevent(POPNA opna, NEVENTPOSITION absolute)
{
	SINT32 l;
	int OPNAidx;
	int v_NEVENT_FMTIMERA, v_NEVENT_FMTIMERB;
	int scale;

	OPNAidx = (opna == &(g_opna[1])) ? 1 : 0;
	v_NEVENT_FMTIMERA = (OPNAidx == 0) ? NEVENT_FMTIMERA : NEVENT_FMTIMER2A;
	v_NEVENT_FMTIMERB = (OPNAidx == 0) ? NEVENT_FMTIMERB : NEVENT_FMTIMER2B;

	l = 18 * (1024 - ((opna->s.reg[0x24] << 2) | (opna->s.reg[0x25] & 3)));
	if (pccore.cpumode & CPUMODE_8MHZ)			/* 4MHz */
	{
		l = (l * 1248) / 625;
	}
	else										/* 5MHz */
	{
		l = (l * 1536) / 625;
	}
	{
		int64_t clk = (int64_t)l * (int64_t)pccore.multiple;
		scale = s_android_opna_timer_scale;
		if (scale > 1)
		{
			clk *= scale;
		}
		if (clk < 1) clk = 1;
		if (clk > 0x3fffffff) clk = 0x3fffffff;
		nevent_set((NEVENTID)v_NEVENT_FMTIMERA, (SINT32)clk, fmport_a, absolute);
	}
}

/**
 * Rise Timer-B
 * @param[in] opna The instance
 * @param[in] absolute If TRUE is absolute
 */
static void set_fmtimerbevent(POPNA opna, NEVENTPOSITION absolute)
{
	SINT32 l;
	int OPNAidx;
	int v_NEVENT_FMTIMERA, v_NEVENT_FMTIMERB;
	int scale;

	OPNAidx = (opna == &(g_opna[1])) ? 1 : 0;
	v_NEVENT_FMTIMERA = (OPNAidx == 0) ? NEVENT_FMTIMERA : NEVENT_FMTIMER2A;
	v_NEVENT_FMTIMERB = (OPNAidx == 0) ? NEVENT_FMTIMERB : NEVENT_FMTIMER2B;

	l = 288 * (256 - opna->s.reg[0x26]);
	if (pccore.cpumode & CPUMODE_8MHZ)			/* 4MHz */
	{
		l = (l * 1248) / 625;
	}
	else
	{											/* 5MHz */
		l = (l * 1536) / 625;
	}
	{
		int64_t clk = (int64_t)l * (int64_t)pccore.multiple;
		scale = s_android_opna_timer_scale;
		if (scale > 1)
		{
			clk *= scale;
		}
		if (clk < 1) clk = 1;
		if (clk > 0x3fffffff) clk = 0x3fffffff;
		nevent_set((NEVENTID)v_NEVENT_FMTIMERB, (SINT32)clk, fmport_b, absolute);
	}
}

/**
 * Timer-A event
 * @param[in] item The item of event
 */
void fmport_a(NEVENTITEM item)
{
	POPNA opna = (POPNA)item->userData;
	BOOL intreq = FALSE;

	if (!opna) return;

	if (item->flag & NEVENT_SETEVENT)
	{
		if (g_pcm86.irq == opna->s.irq)
		{
			intreq = pcm86gen_intrq(1);
			if (!(opna->s.status & 0x01) && g_pcm86.irqflag)
			{
				intreq = TRUE;
			}
		}
		if ((opna->s.reg[0x27] & 0x04) && !(opna->s.status & 0x01))
		{
			opna->s.status |= 0x01;
			intreq = TRUE;
		}
		if ((intreq) && (opna->s.irq != 0xff))
		{
			pic_setirq(opna->s.irq);
		}

		set_fmtimeraevent(opna, NEVENT_RELATIVE);

		if ((opna->s.reg[0x27] & 0xc0) == 0x80)
		{
			opngen_csm(&opna->opngen);
		}
	}
}

/**
 * Timer-B event
 * @param[in] item The item of event
 */
void fmport_b(NEVENTITEM item)
{
	POPNA opna = (POPNA)item->userData;
	BOOL intreq = FALSE;

	if (!opna) return;

	if (item->flag & NEVENT_SETEVENT)
	{
		if (g_pcm86.irq == opna->s.irq)
		{
			intreq = pcm86gen_intrq(1);
			if (!(opna->s.status & 0x02) && g_pcm86.irqflag)
			{
				intreq = TRUE;
			}
		}
		if ((opna->s.reg[0x27] & 0x08) && !(opna->s.status & 0x02))
		{
			opna->s.status |= 0x02;
			intreq = TRUE;
		}
		if ((intreq) && (opna->s.irq != 0xff))
		{
			pic_setirq(opna->s.irq);
		}

		set_fmtimerbevent(opna, NEVENT_RELATIVE);
	}
}

/**
 * Reset
 * @param[in] opna The instance
 * @param[in] nIrq DIPSW
 * @param[in] nTimerA The ID of Timer-A
 * @param[in] nTimerB The ID of Timer-B
 */
void opna_timer(POPNA opna, UINT nIrq, NEVENTID nTimerA, NEVENTID nTimerB)
{
	opna->s.intr = nIrq & 0xc0;
	if (nIrq & 0x10)
	{
		opna->s.irq = s_irqtable[nIrq >> 6];
	}

	g_nevent.item[nTimerA].userData = (INTPTR)opna;
	g_nevent.item[nTimerB].userData = (INTPTR)opna;
}

/**
 * Write the register
 * @param[in] opna The instance
 * @param[in] cData The data
 */
void opna_settimer(POPNA opna, REG8 cData)
{
	int OPNAidx;
	int v_NEVENT_FMTIMERA, v_NEVENT_FMTIMERB;

	OPNAidx = (opna == &(g_opna[1])) ? 1 : 0;
	v_NEVENT_FMTIMERA = (OPNAidx == 0) ? NEVENT_FMTIMERA : NEVENT_FMTIMER2A;
	v_NEVENT_FMTIMERB = (OPNAidx == 0) ? NEVENT_FMTIMERB : NEVENT_FMTIMER2B;

	if (cData & 0x10)
	{
		opna->s.reg[0x27] &= ~0x10;
		opna->s.status &= ~0x01;
	}
	if (cData & 0x20)
	{
		opna->s.reg[0x27] &= ~0x20;
		opna->s.status &= ~0x02;
	}

	opna->s.status &= ~((cData & 0x30) >> 4);
	if (cData & 0x01)
	{
		if (!nevent_iswork((NEVENTID)v_NEVENT_FMTIMERA))
		{
			set_fmtimeraevent(opna, NEVENT_ABSOLUTE);
		}
	}
	else
	{
		nevent_reset((NEVENTID)v_NEVENT_FMTIMERA);
	}

	if (cData & 0x02)
	{
		if (!nevent_iswork((NEVENTID)v_NEVENT_FMTIMERB))
		{
			set_fmtimerbevent(opna, NEVENT_ABSOLUTE);
		}
	}
	else
	{
		nevent_reset((NEVENTID)v_NEVENT_FMTIMERB);
	}

	if ((!(cData & 0x03) || (cData & 0x30)) && (opna->s.irq != 0xff))
	{
		PCM86 pcm86 = &g_pcm86;
		if (pcm86->irq != opna->s.irq || !pcm86->irqflag)
		{
			pic_resetirq(opna->s.irq);
		}
	}
}
